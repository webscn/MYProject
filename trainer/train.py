"""AlphaZero 训练闭环（自对弈 → 训练 → 评估 → 存档）。

Function: 跑通管线并给出验收数字：对随机玩家胜率、一步杀命中率、loss 曲线。
Caller: 命令行 `python trainer/train.py [--smoke|--iterations N ...]`。

注意：目标是证明管线可用，不追棋力。样本按紧凑格式存，避免 8100 维 π 撑爆内存。
"""

import argparse
import os
import sys
import time
from collections import deque

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np
import torch
import torch.nn.functional as F

from encoding import NUM_MOVES
from mate_supervise import build_mate_dataset
from net import build_net, collate_batch
from pretrain import build_dataset, encode_batch, make_batch
from puzzles import eval_puzzles, eval_vs_random, generate_puzzles
from rules import GameState
from selfplay import play_game, play_games


def choose_device(name="auto"):
    if name == "auto":
        return "cuda" if torch.cuda.is_available() else "cpu"
    return name


def compute_loss(net, batch, device):
    x, pi, z = batch
    logits, value = net(x)
    log_prob = F.log_softmax(logits, dim=1)
    loss_p = -(pi * log_prob).sum(dim=1).mean()
    loss_v = F.mse_loss(value, z)
    return loss_p + loss_v, float(loss_p.item()), float(loss_v.item())


def aux_batch(rng, aux, device, batch_size, mate_ratio):
    """监督样本: 一部分杀着题, 其余子力随机局面。返回与自对弈同形的 (x, pi, z)。"""
    material_data, mate_data = aux
    use_mate = mate_data and rng.random() < mate_ratio
    if use_mate:
        picks = rng.integers(0, len(mate_data), size=batch_size)
        rows = [mate_data[int(i)] for i in picks]
        boards = [r[0] for r in rows]
        sides = [r[1] for r in rows]
        indices = [r[2] for r in rows]
        probs = [r[3] for r in rows]
        targets = [r[4] for r in rows]
    else:
        boards, sides, indices, probs, targets = make_batch(rng, material_data, batch_size)
    x = encode_batch(device, boards, sides)
    pi = torch.zeros((len(indices), NUM_MOVES), dtype=torch.float32, device=device)
    for i, (idx, prob) in enumerate(zip(indices, probs)):
        pi[i, torch.tensor(np.asarray(idx), device=device)] = torch.tensor(
            np.asarray(prob), dtype=torch.float32, device=device)
    z = torch.tensor(targets, dtype=torch.float32, device=device)
    return x, pi, z


def train_on_buffer(net, opt, buffer, steps, batch_size, device, log_every=0,
                    aux=None, aux_ratio=0.0, aux_mate_ratio=0.35, rng=None):
    """从 buffer 里随机取 batch 训练 steps 步，返回平均 loss。

    aux 不为空时按 aux_ratio 的比例掺入监督样本——纯自对弈会把"会吃子/会杀"
    这两样本事练丢（run6 实测一步杀从 1.00 掉到 0.05），必须锚住。
    """
    data = list(buffer)
    if not data:
        return 0.0, 0.0
    rng = rng or np.random.default_rng(0)
    net.train()
    total_p = total_v = 0.0
    for step in range(steps):
        if aux is not None and rng.random() < aux_ratio:
            batch = aux_batch(rng, aux, device, batch_size, aux_mate_ratio)
        else:
            idx = rng.integers(0, len(data), size=min(batch_size, len(data)))
            batch = collate_batch([data[int(i)] for i in idx], device)
        opt.zero_grad(set_to_none=True)
        loss, lp, lv = compute_loss(net, batch, device)
        loss.backward()
        torch.nn.utils.clip_grad_norm_(net.parameters(), 5.0)
        opt.step()
        total_p += lp
        total_v += lv
        if log_every and (step + 1) % log_every == 0:
            print(f"    step {step + 1:4d}  policy={lp:.4f}  value={lv:.4f}", flush=True)
    return total_p / steps, total_v / steps


def run_smoke(args):
    device = choose_device(args.device)
    print(f"torch={torch.__version__} device={device} cuda={torch.cuda.is_available()}")
    if device == "cuda":
        print(f"gpu={torch.cuda.get_device_name(0)}")

    net = build_net(channels=32, blocks=2, device=device)
    params = sum(p.numel() for p in net.parameters())
    print(f"smoke net params={params:,}")

    t0 = time.time()
    info = play_game(net, device, sims=24, temp_moves=6, max_plies=80, rng=np.random.default_rng(7))
    dt = time.time() - t0
    samples = info["samples"]
    print(f"selfplay: result={info['result']:+d} plies={info['plies']} samples={len(samples)} "
          f"{dt:.1f}s ({dt / max(info['plies'], 1) * 1000:.0f} ms/ply)")
    if not samples:
        raise SystemExit("smoke failed: no samples collected")

    opt = torch.optim.Adam(net.parameters(), lr=1e-3, weight_decay=1e-4)
    t0 = time.time()
    first, last = None, None
    for step in range(300):
        idx = np.arange(len(samples))
        loss, lp, lv = compute_loss(net, collate_batch([samples[i] for i in idx], device), device)
        opt.zero_grad(set_to_none=True)
        loss.backward()
        opt.step()
        if step == 0:
            first = (lp, lv)
        last = (lp, lv)
    dt = time.time() - t0
    print(f"overfit 300 steps on {len(samples)} samples: {dt:.1f}s "
          f"({dt / 300 * 1000:.1f} ms/step)")
    print(f"  policy {first[0]:.4f} -> {last[0]:.4f}   value {first[1]:.4f} -> {last[1]:.4f}")

    ok_policy = last[0] < first[0] * 0.7
    ok_value = last[1] < first[1] * 0.5
    print(f"  overfit check: policy={'PASS' if ok_policy else 'FAIL'} value={'PASS' if ok_value else 'FAIL'}")

    net.eval()
    puzzles = generate_puzzles(3, seed=3)
    hit = eval_puzzles(net, device, puzzles, sims=32)
    print(f"puzzle probe (3 mate-in-1, 32 sims): hit_rate={hit:.2f}")

    ok = ok_policy and ok_value
    print("SMOKE " + ("PASS" if ok else "FAIL"))
    return 0 if ok else 1


def run_training(args):
    device = choose_device(args.device)
    print(f"torch={torch.__version__} device={device}")
    net = build_net(channels=args.channels, blocks=args.blocks, device=device)
    if args.resume:
        state = torch.load(args.resume, map_location=device)
        net.load_state_dict(state["net"])
        print(f"[resume] loaded {args.resume} (iter {state.get('iter')})", flush=True)
    opt = torch.optim.Adam(net.parameters(), lr=args.lr, weight_decay=1e-4)
    sched = torch.optim.lr_scheduler.CosineAnnealingLR(opt, T_max=max(args.iterations, 1))
    buffer = deque(maxlen=args.buffer)
    puzzles = generate_puzzles(args.puzzles, seed=args.puzzle_seed)
    os.makedirs(args.out, exist_ok=True)
    rng = np.random.default_rng(args.seed)
    aux = None
    if args.aux_ratio > 0:
        print(f"[aux] 准备监督样本: 子力 {args.aux_material} 个 / 杀着 {args.aux_mate} 题", flush=True)
        aux = (build_dataset(rng, args.aux_material, log_every=0),
               build_mate_dataset(args.aux_mate, args.seed + 900))

    for it in range(1, args.iterations + 1):
        net.eval()
        t0 = time.time()
        samples, stats = play_games(net, device=device, games=args.games, sims=args.sims,
                                   temp_moves=args.temp_moves, temp_after=args.temp_after,
                                   dirichlet_eps=args.dirichlet_eps, c_puct=args.c_puct,
                                   opening_plies=args.opening, max_plies=args.max_plies,
                                   adjudicate=args.adjudicate,
                                   seed=args.seed + it)
        buffer.extend(samples)
        game_dt = time.time() - t0
        wins = sum(1 for r, _ in stats if r > 0)
        draws = sum(1 for r, _ in stats if r == 0)
        plies = sum(p for _, p in stats)
        print(f"[iter {it}] games={args.games} red_wins={wins} draws={draws} "
              f"plies={plies} samples=+{len(samples)} buffer={len(buffer)} "
              f"{game_dt:.0f}s ({game_dt / args.games:.1f}s/game)", flush=True)

        t0 = time.time()
        lp, lv = train_on_buffer(net, opt, buffer, args.train_steps, args.batch, device,
                                 aux=aux, aux_ratio=args.aux_ratio,
                                 aux_mate_ratio=args.aux_mate_ratio, rng=rng)
        sched.step()
        print(f"[iter {it}] train steps={args.train_steps} policy={lp:.4f} value={lv:.4f} "
              f"{time.time() - t0:.0f}s", flush=True)

        if it % args.eval_every == 0:
            net.eval()
            win = eval_vs_random(net, device, games=args.eval_games, sims=args.eval_sims,
                                 seed=args.eval_seed, c_puct=args.c_puct,
                                 adjudicate=args.adjudicate, verbose=True)
            hit = eval_puzzles(net, device, puzzles, sims=args.puzzle_sims,
                               seed=args.puzzle_seed, c_puct=args.c_puct)
            print(f"[iter {it}] eval: vs_random={win:.2f} mate_in_1={hit:.2f}", flush=True)
            if win < args.min_win_rate:
                print(f"[iter {it}] WARNING: 对随机玩家胜率低于 {args.min_win_rate:.2f}", flush=True)

        ckpt = os.path.join(args.out, f"iter{it:04d}.pt")
        torch.save({"net": net.state_dict(), "iter": it,
                    "channels": args.channels, "blocks": args.blocks}, ckpt)
        print(f"[iter {it}] saved {ckpt}", flush=True)


def main(argv=None):
    parser = argparse.ArgumentParser(description="AlphaZero 中国象棋训练闭环")
    parser.add_argument("--smoke", action="store_true", help="只跑冒烟测试（过拟合 + 一次自对弈）")
    parser.add_argument("--iterations", type=int, default=1)
    parser.add_argument("--games", type=int, default=4)
    parser.add_argument("--sims", type=int, default=160)
    parser.add_argument("--eval-sims", type=int, default=400)
    parser.add_argument("--eval-games", type=int, default=10)
    parser.add_argument("--eval-every", type=int, default=1)
    parser.add_argument("--eval-seed", type=int, default=77)
    parser.add_argument("--puzzle-seed", type=int, default=3)
    parser.add_argument("--aux-ratio", type=float, default=0.0, help="每个训练步掺监督样本的概率")
    parser.add_argument("--aux-material", type=int, default=8000)
    parser.add_argument("--aux-mate", type=int, default=2500)
    parser.add_argument("--aux-mate-ratio", type=float, default=0.35)
    parser.add_argument("--puzzles", type=int, default=20)
    parser.add_argument("--temp-moves", type=int, default=30)
    parser.add_argument("--temp-after", type=float, default=0.3)
    parser.add_argument("--dirichlet-eps", type=float, default=0.25)
    parser.add_argument("--train-steps", type=int, default=100)
    parser.add_argument("--c-puct", type=float, default=1.5)
    parser.add_argument("--opening", type=int, default=0, help="开局随机手数，打散和棋循环")
    parser.add_argument("--max-plies", type=int, default=200)
    parser.add_argument("--adjudicate", action="store_true", help="判和时按子力裁决（训练期 bootstrap）")
    parser.add_argument("--puzzle-sims", type=int, default=400)
    parser.add_argument("--batch", type=int, default=256)
    parser.add_argument("--buffer", type=int, default=50000)
    parser.add_argument("--blocks", type=int, default=6)
    parser.add_argument("--channels", type=int, default=64)
    parser.add_argument("--lr", type=float, default=1e-3)
    parser.add_argument("--min-win-rate", type=float, default=0.8)
    parser.add_argument("--seed", type=int, default=0)
    parser.add_argument("--resume", default=None, help="从 checkpoint 继续训练")
    parser.add_argument("--device", default="auto")
    parser.add_argument("--out", default=os.path.join(os.path.dirname(os.path.abspath(__file__)), "checkpoints"))
    args = parser.parse_args(argv)
    return run_smoke(args) if args.smoke else run_training(args)


if __name__ == "__main__":
    raise SystemExit(main())
