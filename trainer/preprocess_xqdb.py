"""把 Pikafish 蒸馏数据集（XQDB.db）预处理成训练用二进制样本。

数据来源：ModelScope 
owcan/xiangqi_train_data`
每行是 JSON：{"start_fen": "...", "skip_step": 3, "result": 2,
              "mvs": [{"mv": 35739, "score": 0}, ...]}

用法:
    python preprocess_xqdb.py <XQDB.db> <输出.bin> [--max-positions N] [--seed S]

设计要点:
  * `skip_step` 之前的着法是随机的，score 恒为 0，必须丢弃
  * `mv` 是 2 字节无符号整数：低字节 = 起点，高字节 = 终点
  * 坐标公式 r = (code >> 4) - 3, c = (code & 0xF) - 3，黑方在上
  * `score` 是走完该着之后的局面分，行棋方视角，需换算到红方视角
  * 232 维以外的信息一律不落盘，样本文件只存训练必需字段
"""

import argparse
import json
import os
import random
import sqlite3
import struct
import sys
import time

# ---------------------------------------------------------------- 棋盘与棋子

FEN_TO_PIECE = {
    "K": 5, "A": 4, "B": 3, "N": 2, "R": 1, "C": 6, "P": 7,
    "k": 12, "a": 11, "b": 10, "n": 9, "r": 8, "c": 13, "p": 14,
}

PIECE_NAMES = {
    0: "空",
    1: "車", 2: "馬", 3: "相", 4: "仕", 5: "帥", 6: "炮", 7: "兵",
    8: "車", 9: "馬", 10: "象", 11: "士", 12: "將", 13: "炮", 14: "卒",
}

RED_PIECES = set(range(1, 8))
BLACK_PIECES = set(range(8, 15))


def from_fen(fen):
    """'9/9/4k4/... w' -> (board, side_to_move)。

    board[r][c]：0 空，1..7 红方 車馬相仕帥炮兵，8..14 黑方对应子力。
    side_to_move：0 红方行棋，1 黑方行棋。
    """
    parts = fen.split()
    rows = parts[0].split("/")
    if len(rows) != 10:
        raise ValueError(f"FEN 行数不是 10：{parts[0]}")

    board = [[0] * 9 for _ in range(10)]
    for r, row in enumerate(rows):
        c = 0
        for ch in row:
            if ch.isdigit():
                c += int(ch)
            else:
                if c > 8:
                    raise ValueError(f"FEN 行越界 r={r}：{row}")
                piece = FEN_TO_PIECE.get(ch)
                if piece is None:
                    raise ValueError(f"未知棋符 {ch!r}")
                board[r][c] = piece
                c += 1
        if c != 9:
            raise ValueError(f"FEN 行宽不是 9 r={r}：{row}")

    side_token = parts[1].lower() if len(parts) > 1 else "w"
    side = 0 if side_token in ("w", "r") else 1
    return board, side


# ---------------------------------------------------------------- 动作编码

def build_offsets():
    """50 个位移：0..33 直线（車/炮/將/兵），34..41 馬，42..45 相，46..49 仕。"""
    offsets = []
    for dc in range(1, 9):
        offsets.append((0, dc))
    for dc in range(1, 9):
        offsets.append((0, -dc))
    for dr in range(1, 10):
        offsets.append((dr, 0))
    for dr in range(1, 10):
        offsets.append((-dr, 0))
    offsets.extend([(1, 2), (2, 1), (-1, 2), (-2, 1),
                    (1, -2), (2, -1), (-1, -2), (-2, -1)])
    offsets.extend([(2, 2), (2, -2), (-2, 2), (-2, -2)])
    offsets.extend([(1, 1), (1, -1), (-1, 1), (-1, -1)])

    assert len(offsets) == 50, f"位移表长度 {len(offsets)} != 50"
    return {delta: i for i, delta in enumerate(offsets)}


OFFSET_INDEX = build_offsets()
ACTION_SPACE = 90 * 50  # 4500


def decode_mv(mv):
    """mv -> (from_row, from_col, to_row, to_col)。低字节起点、高字节终点。"""
    low = mv & 0xFF
    high = (mv >> 8) & 0xFF
    return (low >> 4) - 3, (low & 0xF) - 3, (high >> 4) - 3, (high & 0xF) - 3


def encode_action(fr, fc, tr, tc):
    """(起止坐标) -> 0..4499 的动作下标，非法形状返回 -1。"""
    offset = OFFSET_INDEX.get((tr - fr, tc - fc))
    if offset is None:
        return -1
    return (fr * 9 + fc) * 50 + offset


# ---------------------------------------------------------------- 合法性检查

def check_move(board, side, fr, fc, tr, tc):
    """轻量校验：只查双方子力归属与走法形状，不查蹩腿/塞象眼/将帅照面。

    返回 (ok, 原因)。
    """
    if not (0 <= fr <= 9 and 0 <= fc <= 8 and 0 <= tr <= 9 and 0 <= tc <= 8):
        return False, "坐标越界"
    piece = board[fr][fc]
    if piece == 0:
        return False, "起点无子"
    is_red = piece in RED_PIECES
    if is_red != (side == 0):
        return False, "走的是对方棋子"
    target = board[tr][tc]
    if target and (target in RED_PIECES) == is_red:
        return False, "目标是己方棋子"
    if (tr - fr, tc - fc) not in OFFSET_INDEX:
        return False, "走法形状不在 50 位移内"

    kind = piece if is_red else piece - 7
    dr, dc = tr - fr, tc - fc
    adr, adc = abs(dr), abs(dc)
    if kind == 1:            # 車
        return ((adr == 0) != (adc == 0)), "車必须直线"
    if kind == 2:            # 馬
        return ((adr, adc) in ((1, 2), (2, 1))), "馬必须日字"
    if kind == 3:            # 相/象
        return (adr == 2 and adc == 2), "相必须田字"
    if kind == 4:            # 仕/士
        return (adr == 1 and adc == 1), "仕必须斜一格"
    if kind == 5:            # 帥/將
        return ((adr + adc) == 1 or (adr == 1 and adc == 1)), "帥只能走一格"
    if kind == 6:            # 炮
        return ((adr == 0) != (adc == 0)), "炮必须直线"
    if kind == 7:            # 兵/卒
        forward = -1 if is_red else 1
        return ((dr == forward and dc == 0) or (adr == 0 and adc == 1)), "兵只能前进或横走"
    return False, f"未知子力 {kind}"


def has_both_kings(board):
    """随机前缀可能吃掉将帅，这种对局的局面分毫无意义。"""
    has_red = False
    has_black = False
    for row in board:
        for piece in row:
            if piece == 5:
                has_red = True
            elif piece == 12:
                has_black = True
    return has_red and has_black


# ---------------------------------------------------------------- 样本写盘

RECORD = struct.Struct("<90sHhB")  # 棋盘 90 字节 + 动作下标 + 分数(cp) + 行棋方
RECORD_SIZE = RECORD.size

assert RECORD_SIZE == 95


def flatten_board(board):
    """棋盘压成 90 字节，行优先 r0..r9，每行 c0..c8。"""
    buf = bytearray(90)
    index = 0
    for r in range(10):
        for c in range(9):
            buf[index] = board[r][c]
            index += 1
    return bytes(buf)


# ---------------------------------------------------------------- 主流程

def estimate_positions(con, sample_games=2000):
    """抽样估计平均每局可用局面数。"""
    rows = con.execute(
        "SELECT PGN FROM XQPGN LIMIT ?", (sample_games,)).fetchall()
    if not rows:
        return 0.0, 0
    usable = 0
    for (text,) in rows:
        game = json.loads(text)
        usable += max(0, len(game["mvs"]) - game["skip_step"])
    return usable / len(rows), len(rows)


def iter_games(con):
    cur = con.execute("SELECT PGN FROM XQPGN")
    while True:
        batch = cur.fetchmany(2048)
        if not batch:
            return
        for (text,) in batch:
            yield text


def main():
    parser = argparse.ArgumentParser(description="XQDB -> 训练样本二进制")
    parser.add_argument("db", help="XQDB.db 路径")
    parser.add_argument("out", help="输出 .bin 路径")
    parser.add_argument("--max-positions", type=int, default=8_000_000,
                        help="最多导出的局面数（默认 800 万）")
    parser.add_argument("--seed", type=int, default=20261205)
    parser.add_argument("--no-verify", action="store_true",
                        help="跳过走法合法性校验")
    parser.add_argument("--quiet", action="store_true")
    args = parser.parse_args()

    random.seed(args.seed)
    con = sqlite3.connect(f"file:{args.db}?mode=ro", uri=True)

    total_games = con.execute("SELECT COUNT(*) FROM XQPGN").fetchone()[0]
    avg_positions, _ = estimate_positions(con)

    estimated_total = total_games * avg_positions
    keep_prob = 1.0
    if estimated_total > args.max_positions > 0:
        keep_prob = args.max_positions / estimated_total

    if not args.quiet:
        print(f"库       : {args.db}")
        print(f"总对局   : {total_games:,}")
        print(f"平均可用 : {avg_positions:.1f} 个局面/局")
        print(f"预计局面 : {estimated_total:,.0f}")
        print(f"抽样概率 : {keep_prob:.4f}  ->  目标 {args.max_positions:,}")
        print(f"记录大小 : {RECORD_SIZE} 字节/局面")
        print()

    os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)

    written = 0
    games_seen = 0
    games_used = 0
    moves_checked = 0
    bad_moves = 0
    bad_examples = []
    skipped_random = 0
    bad_games = 0
    value_hist = {"win": 0, "draw": 0, "loss": 0}
    started = time.time()

    with open(args.out, "wb") as fh:
        for text in iter_games(con):
            games_seen += 1
            if keep_prob < 1.0 and random.random() >= keep_prob:
                continue

            try:
                game = json.loads(text)
                board, side = from_fen(game["start_fen"])
            except Exception as exc:
                bad_examples.append(f"FEN 解析失败: {exc}")
                continue

            skip = int(game.get("skip_step", 0))
            used_this_game = 0
            # 上一手（非随机）局面分换算到红方视角，恰好等于"当前局面"的精确分值
            previous_value_red = None

            moves = game["mvs"]
            # 随机前缀着法可能是非法的（例如吃掉将帅），照样落到棋盘上，但不再产出样本
            for move_index in range(min(skip, len(moves))):
                skipped_random += 1
                fr, fc, tr, tc = decode_mv(moves[move_index]["mv"])
                if 0 <= fr <= 9 and 0 <= fc <= 8 and 0 <= tr <= 9 and 0 <= tc <= 8:
                    board[tr][tc] = board[fr][fc]
                    board[fr][fc] = 0
                side ^= 1

            if skip >= len(moves):
                continue
            if not has_both_kings(board):
                bad_games += 1
                continue
            kings_red = sum(1 for row in board for piece in row if piece == 5)
            kings_black = sum(1 for row in board for piece in row if piece == 12)

            for move_index in range(skip, len(moves)):
                item = moves[move_index]
                fr, fc, tr, tc = decode_mv(item["mv"])
                action = encode_action(fr, fc, tr, tc)

                if action < 0:
                    bad_moves += 1
                    if len(bad_examples) < 5:
                        bad_examples.append(f"动作下标无效 mv={item['mv']} {fr},{fc}->{tr},{tc}")
                elif not args.no_verify:
                    moves_checked += 1
                    ok, why = check_move(board, side, fr, fc, tr, tc)
                    if not ok:
                        bad_moves += 1
                        if len(bad_examples) < 5:
                            bad_examples.append(
                                f"走法校验失败 {why} mv={item['mv']} {fr},{fc}->{tr},{tc}")

                score = int(item["score"])
                red_to_move = (side == 0)
                value_red = score if red_to_move else -score
                value_red = max(-32000, min(32000, value_red))

                # 用上一手的分值标注当前局面：score_i 是"走完第 i 手之后"的评估，
                # 也就是第 i+1 个局面的精确分值。少一个样本，换零偏移的标签。
                if action >= 0 and previous_value_red is not None \
                        and kings_red > 0 and kings_black > 0:
                    fh.write(RECORD.pack(
                        flatten_board(board), action, previous_value_red, side))
                    written += 1
                    used_this_game += 1

                    if previous_value_red > 200:
                        value_hist["win"] += 1
                    elif previous_value_red < -200:
                        value_hist["loss"] += 1
                    else:
                        value_hist["draw"] += 1

                previous_value_red = value_red

                captured_piece = board[tr][tc]
                if captured_piece == 5:
                    kings_red -= 1
                elif captured_piece == 12:
                    kings_black -= 1
                board[tr][tc] = board[fr][fc]
                board[fr][fc] = 0
                side ^= 1

            if used_this_game:
                games_used += 1

            if 0 < args.max_positions <= written:
                break

            if not args.quiet and games_seen % 200000 == 0:
                elapsed = time.time() - started
                rate = written / max(elapsed, 0.001)
                print(f"  {games_seen:,} 局 / {written:,} 局面 "
                      f"({rate:,.0f}/s, {elapsed:.0f}s)", flush=True)

    elapsed = time.time() - started
    size = os.path.getsize(args.out)

    manifest = {
        "source_db": os.path.abspath(args.db),
        "output": os.path.abspath(args.out),
        "record_size": RECORD_SIZE,
        "positions": written,
        "games_used": games_used,
        "games_scanned": games_seen,
        "keep_prob": keep_prob,
        "seed": args.seed,
        "moves_checked": moves_checked,
        "bad_moves": bad_moves,
        "skipped_random_moves": skipped_random,
        "skipped_missing_king": bad_games,
        "value_hist": value_hist,
        "elapsed_seconds": round(elapsed, 2),
        "action_space": ACTION_SPACE,
    }
    manifest_path = os.path.splitext(args.out)[0] + ".json"
    with open(manifest_path, "w", encoding="utf-8") as fh:
        json.dump(manifest, fh, ensure_ascii=False, indent=2)

    con.close()

    print()
    print(f"输出     : {args.out}  ({size / 1048576:.1f} MB)")
    print(f"局面数   : {written:,}")
    print(f"对局数   : 扫描 {games_seen:,} / 采用 {games_used:,}")
    print(f"随机前缀 : 丢弃 {skipped_random:,} 手，缺失将帅的对局 {bad_games:,}")
    print(f"校验     : {moves_checked:,} 手，失败 {bad_moves}")
    print(f"价值分布 : 胜 {value_hist['win']:,} 和 {value_hist['draw']:,} 负 {value_hist['loss']:,}")
    print(f"耗时     : {elapsed:.1f}s  ({written / max(elapsed, 0.001):,.0f} 局面/秒)")
    print(f"清单     : {manifest_path}")
    if bad_examples:
        print("问题样例 :")
        for item in bad_examples:
            print(f"  - {item}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
