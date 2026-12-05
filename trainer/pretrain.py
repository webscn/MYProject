"""随机局面监督预训练: 让价值头认子力、策略头学会吃子。

自对弈从随机初始化开始, 前几百盘几乎全和, 价值头会坍缩成常数
(实测 checkpoints_r4\iter0002: 领先一車与落后一車都输出 -0.76),
于是 MCTS 的 Q 全是常数, 只能按先验走, 而对随机玩家净亏 11 分子力。

这里用廉价监督信号做冷启动:
  价值目标 = tanh(子力差 / 10), 按行棋方取号
  策略目标 = 合法着按"这一手能吃掉多少子力"的 softmax, 混一点均匀分布
学完再回自对弈微调, 起点就是"会吃子、知道优劣"的棋手。

局面只生成一次并缓存 (合法着枚举是纯 Python, 比前向还慢), 训练时按批抽样。
"""
from __future__ import annotations

import argparse
import os
import time

import numpy as np
import torch
import torch.nn.functional as F

from encoding import NUM_MOVES, encode, move_to_index
from net import build_net
from rules import _count_between, PIECE_VALUE, GameState, find_general, is_checked, material

RED_GENERAL = 5
BLACK_GENERAL = 21


def piece_value(piece_id: int) -> float:
    if piece_id == 0:
        return 0.0
    return float(PIECE_VALUE[(piece_id - 1) % 16])


def _generals_face(board) -> bool:
    red = find_general(board, True)
    black = find_general(board, False)
    if red is None or black is None:
        return False
    if red[1] != black[1]:
        return False
    return _count_between(board, red[0], red[1], black[0], black[1]) == 0


def random_position(rng):
    """随机摆一个双方都不将军的合法局面; 摆不出来返回 None。"""
    board = [[0] * 9 for _ in range(10)]
    board[int(rng.integers(7, 10))][int(rng.integers(3, 6))] = RED_GENERAL
    board[int(rng.integers(0, 3))][int(rng.integers(3, 6))] = BLACK_GENERAL

    empty = [(r, c) for r in range(10) for c in range(9) if board[r][c] == 0]
    rng.shuffle(empty)

    def place(base_id: int, count: int):
        types = [t for t in range(16) if t != 4]
        for _ in range(count):
            if not empty:
                return
            r, c = empty.pop()
            t = int(types[rng.integers(0, len(types))])
            board[r][c] = base_id + t

    place(1, int(rng.integers(0, 7)))
    place(17, int(rng.integers(0, 7)))

    if _generals_face(board):
        return None
    red_to_move = bool(rng.integers(0, 2))
    if is_checked(board, red_to_move):
        return None
    state = GameState([row[:] for row in board], red_to_move)
    if not state.legal_moves():
        return None
    return board, red_to_move


def policy_target(board, moves, temperature: float = 1.5, uniform: float = 0.02):
    """按"这一手吃掉多少子力"给合法着打分, 返回稀疏分布。"""
    gains = np.array([piece_value(board[m[2]][m[3]]) for m in moves], dtype=np.float64)
    logits = gains / temperature
    logits -= logits.max()
    probs = np.exp(logits)
    probs /= probs.sum()
    probs = (1.0 - uniform) * probs + uniform / len(moves)
    return probs


def build_dataset(rng, count: int, log_every: int = 5000):
    data = []
    started = time.time()
    while len(data) < count:
        sampled = random_position(rng)
        if sampled is None:
            continue
        board, red_to_move = sampled
        state = GameState([row[:] for row in board], red_to_move)
        moves = state.legal_moves()
        diff = material(board)
        data.append((
            board,
            red_to_move,
            np.array([move_to_index(m) for m in moves], dtype=np.int64),
            policy_target(board, moves),
            float(np.tanh((diff if red_to_move else -diff) / 10.0)),
        ))
        if log_every and len(data) % log_every == 0:
            print(f"[pretrain] 生成局面 {len(data)}/{count} ({(time.time() - started) / len(data) * 1000:.1f} ms/个)",
                  flush=True)
    print(f"[pretrain] 数据集就绪: {len(data)} 个局面, {time.time() - started:.1f}s", flush=True)
    return data


def make_batch(rng, data, batch_size: int):
    picks = rng.integers(0, len(data), size=batch_size)
    boards, sides, indices, probs, targets = [], [], [], [], []
    for i in picks:
        board, red_to_move, idx, prob, z = data[int(i)]
        boards.append(board)
        sides.append(red_to_move)
        indices.append(idx)
        probs.append(prob)
        targets.append(z)
    return boards, sides, indices, probs, targets


def encode_batch(device, boards, sides):
    tensor = torch.zeros((len(boards), 17, 10, 9), dtype=torch.float32)
    for i, (board, red) in enumerate(zip(boards, sides)):
        tensor[i] = torch.from_numpy(encode(board, red, 0, 0))
    return tensor.to(device)


def material_sense(net, device):
    """价值头是否认子力: 领先一車应明显高于落后一車。"""
    from rules import OPENING

    base = [row[:] for row in OPENING]
    up = [row[:] for row in base]
    up[0][0] = 0
    down = [row[:] for row in base]
    down[9][0] = 0
    out = {}
    with torch.no_grad():
        for name, board in (("up_rook", up), ("down_rook", down)):
            x = torch.from_numpy(encode(board, True, 0, 0))[None].to(device)
            out[name] = float(net(x)[1][0])
    return out


def free_capture_top1(net, device):
    """场上有一只白送的黑車时, 纯策略首选是否吃它。"""
    from rules import OPENING

    board = [row[:] for row in OPENING]
    board[0][0] = 0
    board[5][0] = 1
    board[5][8] = 17
    state = GameState([row[:] for row in board], True)
    moves = state.legal_moves()
    with torch.no_grad():
        x = torch.from_numpy(encode(board, True, 0, 0))[None].to(device)
        logits = net(x)[0][0].cpu().numpy()
    best = moves[int(np.argmax([logits[move_to_index(m)] for m in moves]))]
    captures = [m for m in moves if m[2] == 5 and m[3] == 8]
    return best in captures, len(captures)


def train(args):
    device = args.device
    net = build_net(args.channels, args.blocks, device)
    opt = torch.optim.AdamW(net.parameters(), lr=args.lr, weight_decay=1e-4)
    sched = torch.optim.lr_scheduler.CosineAnnealingLR(opt, T_max=max(args.steps, 1))

    rng = np.random.default_rng(args.seed)
    data = build_dataset(rng, args.dataset)
    print(f"[pretrain] device={device} steps={args.steps} batch={args.batch} "
          f"channels={args.channels} blocks={args.blocks}", flush=True)

    started = time.time()
    for step in range(1, args.steps + 1):
        boards, sides, indices, probs, targets = make_batch(rng, data, args.batch)
        x = encode_batch(device, boards, sides)
        logits, value = net(x)

        pi = torch.zeros((len(indices), NUM_MOVES), dtype=torch.float32, device=device)
        for i, (idx, p) in enumerate(zip(indices, probs)):
            pi[i, torch.tensor(idx, device=device)] = torch.tensor(p, dtype=torch.float32, device=device)
        policy_loss = -(pi * F.log_softmax(logits, dim=1)).sum(1).mean()
        value_loss = F.mse_loss(value, torch.tensor(targets, dtype=torch.float32, device=device))
        loss = policy_loss + value_loss

        opt.zero_grad(set_to_none=True)
        loss.backward()
        torch.nn.utils.clip_grad_norm_(net.parameters(), 5.0)
        opt.step()
        sched.step()

        if step % args.log_every == 0 or step == 1:
            print(f"[pretrain] step {step}/{args.steps} loss={loss.item():.4f} "
                  f"policy={policy_loss.item():.4f} value={value_loss.item():.4f} "
                  f"({(time.time() - started) / step * 1000:.1f} ms/step)", flush=True)

    net.eval()
    sense = material_sense(net, device)
    took, n_cap = free_capture_top1(net, device)
    print(f"[pretrain] 价值头: 领先一車={sense['up_rook']:+.2f} 落后一車={sense['down_rook']:+.2f} "
          f"(差 {sense['up_rook'] - sense['down_rook']:+.2f})")
    print(f"[pretrain] 白吃黑車: 纯策略首选吃子={took} (可选吃法 {n_cap} 个)")

    path = args.out or os.path.join(os.path.dirname(os.path.abspath(__file__)), "checkpoints_pre", "iter0000.pt")
    os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
    torch.save({"iter": 0, "channels": args.channels, "blocks": args.blocks, "net": net.state_dict()}, path)
    print(f"[pretrain] saved {path}")
    return net


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--steps", type=int, default=3000)
    ap.add_argument("--batch", type=int, default=256)
    ap.add_argument("--dataset", type=int, default=40000)
    ap.add_argument("--lr", type=float, default=1e-3)
    ap.add_argument("--channels", type=int, default=64)
    ap.add_argument("--blocks", type=int, default=6)
    ap.add_argument("--seed", type=int, default=7)
    ap.add_argument("--log-every", type=int, default=200)
    ap.add_argument("--device", default="cuda" if torch.cuda.is_available() else "cpu")
    ap.add_argument("--out", default="")  # 空=脚本目录下的 checkpoints_pre/iter0000.pt
    args = ap.parse_args()
    train(args)


if __name__ == "__main__":
    main()
