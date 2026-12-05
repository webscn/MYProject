"""独立评估入口：对已保存的 checkpoint 复现交接文档的固定种子评估协议。

Function: 只加载权重，输出一步杀命中率 / 对随机得分率 / 平均净子力，可一次比较多个 .pt。
Caller: `python trainer/eval_ckpt.py --ckpt trainer/checkpoints_r9/iter0006.pt --label r9`。

协议与交接文档 8.2 节一致：一步杀 40 题（seed 3、800 模拟）、对随机 10 盘（seed 77、200 模拟、
判和按子力裁决），净子力取对随机那 10 盘里网络视角的均值。不做任何训练，也不写权重。
"""

import argparse
import io
import os
import re
import sys
from contextlib import redirect_stdout

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import torch

from net import build_net
from puzzles import eval_puzzles, eval_vs_random, generate_puzzles


def choose_device(name="auto"):
    if name == "auto":
        return "cuda" if torch.cuda.is_available() else "cpu"
    return name


def load_net(path, device):
    state = torch.load(path, map_location=device)
    net = build_net(channels=state.get("channels", 64), blocks=state.get("blocks", 6), device=device)
    net.load_state_dict(state["net"])
    net.eval()
    return net, state.get("iter")


def evaluate(path, device, args):
    net, iteration = load_net(path, device)
    puzzles = generate_puzzles(args.puzzles, seed=args.puzzle_seed)
    mate = eval_puzzles(net, device, puzzles, sims=args.sims_puzzle, seed=args.puzzle_seed,
                        min_visits=args.min_visits, mate_override=args.mate_override)

    captured = io.StringIO()
    with redirect_stdout(captured):
        score = eval_vs_random(net, device, games=args.games, sims=args.sims_game,
                               seed=args.seed, adjudicate=args.adjudicate, verbose=True,
                               min_visits=args.min_visits)
    detail = captured.getvalue()
    sys.stdout.write(detail)

    material_match = re.search(r"avg_material_for_net=([+-][\d.]+)", detail)
    draws_match = re.search(r"draws=(\d+)/(\d+)", detail)
    return {
        "path": path,
        "iteration": iteration,
        "mate": mate,
        "score": score,
        "material": float(material_match.group(1)) if material_match else float("nan"),
        "draws": draws_match.group(0) if draws_match else "-",
    }


def main(argv=None):
    parser = argparse.ArgumentParser(description="checkpoint 独立评估（固定种子协议）")
    parser.add_argument("--ckpt", nargs="+", required=True, help="一个或多个 .pt 路径")
    parser.add_argument("--label", nargs="*", default=None, help="与 --ckpt 一一对应的显示名")
    parser.add_argument("--puzzles", type=int, default=40)
    parser.add_argument("--games", type=int, default=10)
    parser.add_argument("--sims-game", type=int, default=200)
    parser.add_argument("--sims-puzzle", type=int, default=800)
    parser.add_argument("--seed", type=int, default=77)
    parser.add_argument("--puzzle-seed", type=int, default=3)
    parser.add_argument("--adjudicate", action="store_true", default=True,
                        help="判和按子力裁决（与训练期口径一致）")
    parser.add_argument("--no-adjudicate", dest="adjudicate", action="store_false")
    parser.add_argument("--min-visits", type=int, default=0,
                        help="根节点每个合法着法保底访问次数（0=关闭，原行为）")
    parser.add_argument("--mate-override", action="store_true",
                        help="一步杀先跑规则枚举（命中即通过），度量的是规则+网络混合系统")
    parser.add_argument("--device", default="auto")
    args = parser.parse_args(argv)

    labels = args.label or []
    if labels and len(labels) != len(args.ckpt):
        parser.error("--label 数量必须与 --ckpt 一致")

    device = choose_device(args.device)
    print(f"torch={torch.__version__} device={device} "
          f"puzzles={args.puzzles}(sims={args.sims_puzzle}) "
          f"games={args.games}(sims={args.sims_game}) adjudicate={args.adjudicate} "
          f"min_visits={args.min_visits} mate_override={args.mate_override}", flush=True)

    rows = []
    for index, path in enumerate(args.ckpt):
        if not os.path.exists(path):
            print(f"[skip] 不存在: {path}", flush=True)
            continue
        label = labels[index] if labels else os.path.basename(os.path.dirname(path))
        print(f"\n=== {label} ({path}) ===", flush=True)
        rows.append((label, evaluate(path, device, args)))

    print("\nlabel            iter  mate_in_1  vs_random  material  draws")
    for label, row in rows:
        print(f"{label:<16} {str(row['iteration']):>4}  {row['mate']:>9.2f}  "
              f"{row['score']:>9.2f}  {row['material']:>+8.1f}  {row['draws']}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
