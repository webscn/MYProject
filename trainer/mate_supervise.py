"""杀着监督阶段: 专门教会网络"一步杀"。

自对弈只从"子力"学起, 先验里杀着的概率与其它着法同量级, 一步杀命中率在
0.2~0.95 之间乱跳。这里用题目监督直接补这一课:
  策略目标 = 所有"走完即杀"的着法上的均匀分布
  价值目标 = +1（行棋方必胜）
同时混入 30% 子力局面（价值 tanh(子力差/10) + 吃子策略）, 防止把会吃子的本事练丢。

题库生成与验收题库不同源: 这里额外撒炮和马、允许兵, 题目更多样。
"""
from __future__ import annotations

import argparse
import os
import sys
import time

import numpy as np
import torch
import torch.nn.functional as F

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from encoding import NUM_MOVES, encode, move_to_index
from net import build_net
from pretrain import build_dataset, encode_batch, make_batch, material_sense, policy_target
from puzzles import apply_move, eval_puzzles, eval_vs_random, generate_puzzles
from rules import GameState, is_checkmate, is_checked, legal_moves

RED_GENERAL, BLACK_GENERAL = 5, 21
RED_ROOKS = (1, 9)
RED_HORSES = (2, 8)
RED_CANNONS = (10, 11)
RED_PAWN = 12


def _blank():
    return [[0] * 9 for _ in range(10)]


def mate_puzzles(count: int, seed: int = 0):
    """造"红方一步杀"局面: 红帥+黑將固定, 其余红子随机撒。"""
    rng = np.random.default_rng(seed)
    out = []
    tries = 0
    while len(out) < count and tries < 400000:
        tries += 1
        board = _blank()
        board[int(rng.integers(0, 3))][int(rng.integers(3, 6))] = BLACK_GENERAL
        board[int(rng.integers(7, 10))][int(rng.integers(3, 6))] = RED_GENERAL

        squares = [(r, c) for r in range(10) for c in range(9) if board[r][c] == 0]
        rng.shuffle(squares)
        slot = 0
        for _ in range(int(rng.integers(1, 3))):        # 1~2 只車
            if slot < len(squares):
                board[squares[slot][0]][squares[slot][1]] = RED_ROOKS[int(rng.integers(0, 2))]
                slot += 1
        if rng.random() < 0.45 and slot < len(squares):
            board[squares[slot][0]][squares[slot][1]] = RED_HORSES[int(rng.integers(0, 2))]
            slot += 1
        if rng.random() < 0.35 and slot < len(squares):
            board[squares[slot][0]][squares[slot][1]] = RED_CANNONS[int(rng.integers(0, 2))]
            slot += 1
        if rng.random() < 0.30 and slot < len(squares):
            board[squares[slot][0]][squares[slot][1]] = RED_PAWN + int(rng.integers(0, 5))
            slot += 1

        if is_checked(board, True) or is_checked(board, False):
            continue
        if len(legal_moves(board, False)) < 2:
            continue
        mates = [m for m in legal_moves(board, True) if is_checkmate(apply_move(board, m), False)]
        if not mates:
            continue
        out.append((board, mates))
    return out


def build_mate_dataset(count: int, seed: int):
    started = time.time()
    puzzles = mate_puzzles(count, seed)
    data = []
    for board, mates in puzzles:
        idx = np.array([move_to_index(m) for m in mates], dtype=np.int64)
        probs = np.full(len(idx), 1.0 / len(idx), dtype=np.float64)
        data.append((board, True, idx, probs, 1.0))
    print(f"[mate] 题库就绪: {len(data)} 题 / {time.time() - started:.1f}s", flush=True)
    return data


def train(args):
    device = args.device
    net = build_net(args.channels, args.blocks, device)
    state = torch.load(args.init, map_location=device)
    net.load_state_dict(state["net"])
    print(f"[mate] 从 {args.init} 初始化", flush=True)
    if args.freeze_value:
        # 杀着是策略问题: 一步杀的子节点就是终局, MCTS 不需要价值头也能看见 +1。
        # 冻结价值头(含 BN 统计)以免 +1 目标把"认子力"的能力冲掉。
        for name, param in net.named_parameters():
            if name.startswith("value"):
                param.requires_grad_(False)
        for module in (net.value_conv, net.value_bn, net.value_fc1, net.value_fc2):
            module.eval()
        print("[mate] 价值头已冻结（本阶段只训策略）", flush=True)
    if args.freeze_tower_bn:
        # 共享主干的 BN running mean/var 会被杀着题分布带偏（诊断实测吃掉约 45% 子力），
        # 冻住它们：只固化统计量，BN 的 weight/bias 照常训练。
        frozen = 0
        for module_name, module in net.named_modules():
            if isinstance(module, torch.nn.BatchNorm2d) and module_name.startswith("tower"):
                module.eval()
                frozen += 1
        print(f"[mate] tower BN 已冻结（{frozen} 层 running stats 不再更新）", flush=True)

    rng = np.random.default_rng(args.seed)
    mates = build_mate_dataset(args.puzzles, args.seed)
    material_data = build_dataset(rng, args.material, log_every=0)

    opt = torch.optim.AdamW(net.parameters(), lr=args.lr, weight_decay=1e-4)
    sched = torch.optim.lr_scheduler.CosineAnnealingLR(opt, T_max=max(args.steps, 1))

    started = time.time()
    for step in range(1, args.steps + 1):
        if rng.random() < args.material_ratio:
            batch = make_batch(rng, material_data, args.batch)
        else:
            picks = rng.integers(0, len(mates), size=args.batch)
            batch = ([], [], [], [], [])
            for i in picks:
                board, red, idx, prob, z = mates[int(i)]
                batch[0].append(board)
                batch[1].append(red)
                batch[2].append(idx)
                batch[3].append(prob)
                batch[4].append(z)

        boards, sides, indices, probs, targets = batch
        x = encode_batch(device, boards, sides)
        logits, value = net(x)

        pi = torch.zeros((len(indices), NUM_MOVES), dtype=torch.float32, device=device)
        for i, (idx, p) in enumerate(zip(indices, probs)):
            pi[i, torch.tensor(idx, device=device)] = torch.tensor(p, dtype=torch.float32, device=device)
        policy_loss = -(pi * F.log_softmax(logits, dim=1)).sum(1).mean()
        value_loss = F.mse_loss(value, torch.tensor(targets, dtype=torch.float32, device=device))
        loss = policy_loss + (0.0 if args.freeze_value else args.value_weight) * value_loss

        opt.zero_grad(set_to_none=True)
        loss.backward()
        torch.nn.utils.clip_grad_norm_(net.parameters(), 5.0)
        opt.step()
        sched.step()
        if step % args.log_every == 0 or step == 1:
            print(f"[mate] step {step}/{args.steps} loss={loss.item():.3f} "
                  f"policy={policy_loss.item():.3f} value={value_loss.item():.4f} "
                  f"({(time.time() - started) / step * 1000:.0f} ms/step)", flush=True)

    net.eval()
    sense = material_sense(net, device)
    print(f"[mate] 价值头: 领先一車={sense['up_rook']:+.2f} 落后一車={sense['down_rook']:+.2f}", flush=True)

    eval_puzzles_set = generate_puzzles(count=args.eval_puzzles, seed=3)
    mate_rate = eval_puzzles(net, device, eval_puzzles_set, sims=args.eval_sims, seed=3)
    win = eval_vs_random(net, device, games=args.eval_games, sims=200, seed=77,
                         adjudicate=True, verbose=True)
    print(f"[mate] 验收: mate_in_1={mate_rate:.2f} vs_random={win:.2f}", flush=True)

    path = args.out
    os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
    torch.save({"iter": 0, "channels": args.channels, "blocks": args.blocks, "net": net.state_dict()}, path)
    print(f"[mate] saved {path}", flush=True)
    return net


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--init", required=True)
    ap.add_argument("--out", default="")
    ap.add_argument("--puzzles", type=int, default=2500)
    ap.add_argument("--material", type=int, default=8000, help="混入的子力局面数")
    ap.add_argument("--material-ratio", type=float, default=0.4)
    ap.add_argument("--steps", type=int, default=1500)
    ap.add_argument("--batch", type=int, default=128)
    ap.add_argument("--lr", type=float, default=3e-4)
    ap.add_argument("--value-weight", type=float, default=1.0)
    ap.add_argument("--freeze-value", action="store_true", help="只训策略头, 冻结价值头")
    ap.add_argument("--freeze-tower-bn", action="store_true",
                    help="冻结 tower 的 BatchNorm running stats（防共享主干统计漂移）")
    ap.add_argument("--channels", type=int, default=64)
    ap.add_argument("--blocks", type=int, default=6)
    ap.add_argument("--seed", type=int, default=13)
    ap.add_argument("--log-every", type=int, default=250)
    ap.add_argument("--eval-puzzles", type=int, default=40)
    ap.add_argument("--eval-sims", type=int, default=800)
    ap.add_argument("--eval-games", type=int, default=10)
    ap.add_argument("--device", default="cuda" if torch.cuda.is_available() else "cpu")
    args = ap.parse_args()
    if not args.out:
        args.out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "checkpoints_mate", "iter0000.pt")
    train(args)


if __name__ == "__main__":
    main()
