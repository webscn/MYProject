"""Java 规则与 Python 规则的差分测试。

Function: 随机/构造局面喂给 tools/RulesDump.java，逐项比对合法着、将军、将死、困毙。
Caller: 命令行 `python trainer/diff_test.py [--cases 300]`；改动任一端的规则后必跑。

协议：stdin 每行 `side 90 个棋子编号`；stdout 每行
`side|checkedRed|checkedBlack|mateRed|mateBlack|staleRed|staleBlack|n|fr,fc,tr,tc;...`
"""
from __future__ import annotations

import argparse
import os
import subprocess
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from rules import (
    GameState, OPENING, is_checkmate, is_checked, is_stalemate, legal_moves,
)

PROJECT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CLASSES = os.path.join(PROJECT, "out")
DUMP = os.path.join(PROJECT, "tools", "RulesDump.java")


def render(board) -> str:
    """把局面画成可读文本，方便看差异。"""
    chars = {}
    names = "車馬相仕帥仕相馬車炮炮兵兵兵兵兵"
    for i, ch in enumerate(names):
        chars[i + 1] = ch
        chars[i + 17] = ch.lower()
    lines = []
    for r in range(10):
        row = []
        for c in range(9):
            pid = board[r][c]
            row.append(chars.get(pid, ".") if pid else ".")
        lines.append("  " + " ".join(row))
    return "\n".join(lines)


def random_positions(count: int, seed: int):
    from pretrain import random_position

    rng = np.random.default_rng(seed)
    out = []
    while len(out) < count:
        sampled = random_position(rng)
        if sampled is not None:
            out.append(sampled)
    return out


def crafted_positions():
    """几个容易出分歧的手工局面：开局、单将照面、被将军、将死。"""
    out = [([row[:] for row in OPENING], True), ([row[:] for row in OPENING], False)]

    facing = [[0] * 9 for _ in range(10)]
    facing[0][4] = 21
    facing[9][4] = 5
    out.append((facing, True))

    mate = [[0] * 9 for _ in range(10)]
    mate[0][4] = 21
    mate[1][3] = 1
    mate[2][4] = 1
    mate[9][4] = 5
    out.append((mate, False))

    checked = [[0] * 9 for _ in range(10)]
    checked[0][4] = 21
    checked[9][4] = 5
    checked[8][0] = 1
    checked[0][0] = 17
    out.append((checked, True))
    return out


def java_dump(positions) -> list:
    if not os.path.isdir(CLASSES):
        raise SystemExit(f"找不到 {CLASSES}，先编译：javac -encoding UTF-8 -d out *.java")
    payload = []
    for board, side in positions:
        cells = " ".join(str(board[r][c]) for r in range(10) for c in range(9))
        payload.append(("1" if side else "0") + " " + cells)
    proc = subprocess.run(
        ["java", "-cp", "out", "RulesDump"],
        input="\n".join(payload) + "\n",
        capture_output=True, text=True, encoding="utf-8", cwd=PROJECT,
    )
    if proc.returncode != 0:
        raise SystemExit("RulesDump 失败:\n" + proc.stderr)
    return [line for line in proc.stdout.strip().splitlines() if line]


def python_side(board, side: bool):
    moves = legal_moves(board, side)
    return {
        "checkedRed": is_checked(board, True),
        "checkedBlack": is_checked(board, False),
        "mateRed": is_checkmate(board, True),
        "mateBlack": is_checkmate(board, False),
        "staleRed": is_stalemate(board, True),
        "staleBlack": is_stalemate(board, False),
        "moves": {tuple(m) for m in moves},
    }


def compare(positions, lines) -> int:
    bad = 0
    for (board, side), line in zip(positions, lines):
        parts = line.split("|")
        got = {
            "checkedRed": parts[1] == "1",
            "checkedBlack": parts[2] == "1",
            "mateRed": parts[3] == "1",
            "mateBlack": parts[4] == "1",
            "staleRed": parts[5] == "1",
            "staleBlack": parts[6] == "1",
            "moves": {tuple(int(x) for x in m.split(",")) for m in parts[8].split(";") if m},
        }
        want = python_side(board, side)
        diffs = [k for k in want if want[k] != got[k]]
        if diffs:
            bad += 1
            print(f"[差异] side={'红' if side else '黑'} 字段={diffs}")
            for k in diffs:
                if k == "moves":
                    only_java = sorted(got[k] - want[k])[:8]
                    only_py = sorted(want[k] - got[k])[:8]
                    print(f"  仅 Java: {only_java}")
                    print(f"  仅 Python: {only_py}")
                else:
                    print(f"  {k}: java={got[k]} python={want[k]}")
            print(render(board))
            if bad >= 5:
                print("(只显示前 5 个差异局面)")
                break
    return bad


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--cases", type=int, default=300)
    ap.add_argument("--seed", type=int, default=0)
    args = ap.parse_args()

    positions = crafted_positions() + random_positions(args.cases, args.seed)
    print(f"比对 {len(positions)} 个局面（{len(crafted_positions())} 个手工 + "
          f"{len(positions) - len(crafted_positions())} 个随机）")
    lines = java_dump(positions)
    if len(lines) != len(positions):
        raise SystemExit(f"输出行数不符: {len(lines)} != {len(positions)}")
    bad = compare(positions, lines)
    if bad == 0:
        print("DIFF TEST PASS: Java 与 Python 规则逐局面一致")
        return 0
    print(f"DIFF TEST FAIL: {bad} 个局面不一致")
    return 1


if __name__ == "__main__":
    sys.exit(main())
