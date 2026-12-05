"""BN 漂移诊断：不训练、不改权重，判定"主干污染"是真还是 BN 统计假象。

Function: 同一个权重分别用"漂移后的 BN 统计"与"自然局面重估的 BN 统计"评估，
          若后者恢复子力，说明权重没坏、只是 running stats 漂移，无需重训。
Caller: python trainer/diag_bn.py --ckpt trainer/checkpoints_r9mate/iter0000.pt \
                                   --ref trainer/checkpoints_r9/iter0006.pt

输出三段：
  A1 候选网络原样（漂移的 BN）            mate / vs_random / material
  A2 同权重、BN 统计用自然局面重估（零梯度）
  B  tower / policy / value 三组梯度范数 验证"价值头更新不足"这一说法

不做梯度更新，不保存权重，不写 buffer。
"""

import argparse
import copy
import io
import os
import re
import sys
from contextlib import redirect_stdout

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np
import torch
import torch.nn as nn
import torch.nn.functional as F

from encoding import NUM_MOVES, encode
from mate_supervise import build_mate_dataset
from net import build_net
from pretrain import build_dataset
from puzzles import eval_puzzles, eval_vs_random, generate_puzzles
from selfplay import play_game


def choose_device(name="auto"):
    if name == "auto":
        return "cuda" if torch.cuda.is_available() else "cpu"
    return name


def load_net(path, device):
    state = torch.load(path, map_location=device)
    net = build_net(channels=state.get("channels", 64), blocks=state.get("blocks", 6), device=device)
    net.load_state_dict(state["net"])
    net.eval()
    return net


def collect_natural(net, device, games=3, sims=60, max_plies=60, seed=5):
    """用参考网络自对弈，收集"自然分布"的局面（BN 重估的校准集）。"""
    rng = np.random.default_rng(seed)
    samples = []
    for _ in range(games):
        info = play_game(net, device=device, sims=sims, temp_moves=12, temp_after=0.3,
                         max_plies=max_plies, rng=rng, opening_plies=6)
        samples.extend(info["samples"])
    return samples


def recalibrate_bn(net, samples, device, epochs=3, batch=32):
    """复制一份网络，用自然局面把 BN 的 running mean/var 重估一遍（无梯度）。"""
    net = copy.deepcopy(net)
    net.train()
    bn_layers = [m for m in net.modules() if isinstance(m, nn.BatchNorm2d)]
    for m in bn_layers:
        m.reset_running_stats()
        m.momentum = 0.1
    xs = np.stack([encode(b, red, rep, ply) for (b, red, rep, ply, *_rest) in samples])
    x_all = torch.from_numpy(xs).to(device)
    with torch.no_grad():
        for _ in range(epochs):
            for i in range(0, len(x_all), batch):
                net(x_all[i:i + batch])
    net.eval()
    return net, len(bn_layers), len(x_all)


def measure(net, device, puzzles, games=10, sims_game=200, sims_puzzle=800):
    mate = eval_puzzles(net, device, puzzles, sims=sims_puzzle, seed=3)
    captured = io.StringIO()
    with redirect_stdout(captured):
        score = eval_vs_random(net, device, games=games, sims=sims_game,
                               seed=77, adjudicate=True, verbose=True)
    detail = captured.getvalue()
    sys.stdout.write(detail)
    match = re.search(r"avg_material_for_net=([+-][\d.]+)", detail)
    return mate, score, (float(match.group(1)) if match else float("nan"))


def batch_from_rows(rows, device, batch_size, rng):
    picks = rng.integers(0, len(rows), size=batch_size)
    xs, pis, zs = [], [], []
    for i in picks:
        board, red, idx, prob, z = rows[int(i)]
        xs.append(encode(board, red, 0, 0))
        pi = np.zeros(NUM_MOVES, dtype=np.float32)
        pi[np.asarray(idx, dtype=np.int64)] = np.asarray(prob, dtype=np.float32)
        pis.append(pi)
        zs.append(z)
    return (torch.from_numpy(np.stack(xs)).to(device),
            torch.from_numpy(np.stack(pis)).to(device),
            torch.from_numpy(np.asarray(zs, dtype=np.float32)).to(device))


def group_of(name):
    if name.startswith("tower"):
        return "tower"
    if name.startswith("policy"):
        return "policy"
    if name.startswith("value"):
        return "value"
    return "stem"


def grad_report(net, device, mate_rows, material_rows, seed=0, batch_size=256):
    """三种数据上各做一次 1:1 loss 反传，打印各组梯度范数。不 step。"""
    rng = np.random.default_rng(seed)
    net.train()
    rows_by_name = {"mate": mate_rows, "material": material_rows}
    report = {}
    for name, rows in rows_by_name.items():
        x, pi, z = batch_from_rows(rows, device, batch_size, rng)
        logits, value = net(x)
        loss_p = -(pi * F.log_softmax(logits, dim=1)).sum(1).mean()
        loss_v = F.mse_loss(value, z)
        net.zero_grad(set_to_none=True)
        (loss_p + loss_v).backward()
        groups = {"stem": 0.0, "tower": 0.0, "policy": 0.0, "value": 0.0}
        counts = {k: 0 for k in groups}
        for param_name, param in net.named_parameters():
            if param.grad is None:
                continue
            key = group_of(param_name)
            groups[key] += float(param.grad.pow(2).sum())
            counts[key] += param.numel()
        report[name] = (float(loss_p), float(loss_v),
                        {k: float(np.sqrt(v)) for k, v in groups.items()}, counts)
        net.zero_grad(set_to_none=True)
    return report


def main(argv=None):
    parser = argparse.ArgumentParser(description="BN 漂移诊断（不训练）")
    parser.add_argument("--ckpt", required=True, help="要诊断的权重（如 checkpoints_r9mate/iter0000.pt）")
    parser.add_argument("--ref", required=True, help="同源网络，用于生成自然局面校准集（如 checkpoints_r9/iter0006.pt）")
    parser.add_argument("--games", type=int, default=10)
    parser.add_argument("--puzzles", type=int, default=40)
    parser.add_argument("--calib-games", type=int, default=3)
    parser.add_argument("--calib-sims", type=int, default=60)
    parser.add_argument("--calib-plies", type=int, default=60)
    parser.add_argument("--calib-epochs", type=int, default=3)
    parser.add_argument("--skip-grad", action="store_true")
    parser.add_argument("--save", default="", help="把 BN 重估后的权重落盘到该路径（可选）")
    parser.add_argument("--device", default="auto")
    args = parser.parse_args(argv)

    device = choose_device(args.device)
    print(f"torch={torch.__version__} device={device} "
          f"puzzles={args.puzzles} games={args.games}", flush=True)

    cand = load_net(args.ckpt, device)
    ref = load_net(args.ref, device)
    puzzles = generate_puzzles(args.puzzles, seed=3)

    print(f"\n[calib] 用 {args.ref} 自对弈 {args.calib_games} 盘（"
          f"sims={args.calib_sims}, max_plies={args.calib_plies}）收集自然局面", flush=True)
    natural = collect_natural(ref, device, games=args.calib_games,
                              sims=args.calib_sims, max_plies=args.calib_plies)
    print(f"[calib] 自然局面 {len(natural)} 个", flush=True)

    rows = []
    print(f"\n=== A1 原样（训练后漂移的 BN 统计）===", flush=True)
    mate, score, material = measure(cand, device, puzzles, games=args.games)
    rows.append(("A1 原样(漂移BN)", mate, score, material))

    rec, n_bn, n_calib = recalibrate_bn(cand, natural, device, epochs=args.calib_epochs)
    print(f"\n=== A2 同权重 + BN 重估（{n_bn} 个 BN 层, {n_calib} 个自然局面 × "
          f"{args.calib_epochs} 轮）===", flush=True)
    mate, score, material = measure(rec, device, puzzles, games=args.games)
    rows.append(("A2 BN重估", mate, score, material))

    if args.save:
        raw = torch.load(args.ckpt, map_location="cpu")
        os.makedirs(os.path.dirname(args.save) or ".", exist_ok=True)
        torch.save({"iter": 0,
                    "channels": raw.get("channels", 64),
                    "blocks": raw.get("blocks", 6),
                    "net": {k: v.detach().cpu() for k, v in rec.state_dict().items()}},
                   args.save)
        print(f"\n[save] BN 重估后的权重 -> {args.save}", flush=True)

    print("\n" + "=" * 64)
    print("label                mate_in_1  vs_random  material")
    for label, mate, score, material in rows:
        print(f"{label:<20} {mate:>9.2f}  {score:>9.2f}  {material:>+8.1f}")

    if not args.skip_grad:
        print("\n[B] 梯度范数（1:1 loss 反传一次，不 step）", flush=True)
        mate_rows = build_mate_dataset(500, 900)
        material_rows = build_dataset(np.random.default_rng(7), 2000, log_every=0)
        # 梯度反传会把 BN 切到 train() 并改写 running stats，故在副本上做。
        report = grad_report(copy.deepcopy(ref), device, mate_rows, material_rows)
        print(f"\n{'数据':<10} {'loss_p':>7} {'loss_v':>7} "
              f"{'stem':>9} {'tower':>9} {'policy':>9} {'value':>9}")
        for name, (lp, lv, groups, counts) in report.items():
            print(f"{name:<10} {lp:>7.3f} {lv:>7.4f} "
                  f"{groups['stem']:>9.4f} {groups['tower']:>9.4f} "
                  f"{groups['policy']:>9.4f} {groups['value']:>9.4f}")
        counts = report["material"][3]
        print(f"\n参数量     stem={counts['stem']:,} tower={counts['tower']:,} "
              f"policy={counts['policy']:,} value={counts['value']:,}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
