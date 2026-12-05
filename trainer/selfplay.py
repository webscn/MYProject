"""自对弈数据生成。

Function: 用当前网络 + MCTS 自己下完整一盘，收集（局面, π, z）紧凑样本。
Caller: train.py 的主循环与冒烟测试。
"""

import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np

from mcts import sample_move, search
from net import make_policy_fn
from rules import GameState, material


def play_game(net, device="cpu", sims=160, temp_moves=30, temp_after=0.3,
              dirichlet_eps=0.25, max_plies=200, rng=None, collect=True, c_puct=1.5,
              opening_plies=0, adjudicate=False, adjudicate_margin=1.0):
    """下一盘自对弈。返回 {'samples', 'result'(1 红胜/-1 黑胜/0 和), 'plies', 'red_moves'}。

    opening_plies > 0 时，开局双方各随机走这么多手（不收集样本），用来打散开局、
    避免早期网络反复走进同一套和棋循环（重复局面 → z=0 → 价值头退化成常量）。
    """
    rng = rng or np.random.default_rng()
    policy_fn = make_policy_fn(net, device)
    state = GameState(max_ply=max_plies)
    samples = []

    while state.ply < opening_plies:
        moves = state.legal_moves()
        if not moves:
            break
        state.make_move(moves[int(rng.integers(0, len(moves)))])

    while True:
        if state.winner_red() is not None:
            break
        temperature = 1.0 if state.ply < temp_moves else temp_after
        pi, _root = search(state, policy_fn, simulations=sims, c_puct=c_puct,
                           dirichlet_eps=dirichlet_eps,
                           temperature=temperature, rng=rng)
        idx = np.flatnonzero(pi)
        if collect and idx.size:
            samples.append((
                np.asarray(state.board, dtype=np.uint8),
                state.red_to_move,
                state.rep_count(),
                state.ply,
                idx.astype(np.int32),
                pi[idx].astype(np.float32),
            ))
        move = sample_move(pi, rng)
        if move is None:
            break
        state.make_move(move)

    result = state.winner_red()
    if result is None:
        result = 0
    if adjudicate and result == 0:
        # 训练期裁决（bootstrap）：重复/超手判和时按子力定胜负，给价值头一个有梯度的目标。
        diff = material(state.board)
        if diff >= adjudicate_margin:
            result = 1
        elif diff <= -adjudicate_margin:
            result = -1
    filled = []
    for board, red_to_move, rep, ply, idx, probs in samples:
        z = 0.0 if result == 0 else (float(result) if red_to_move else -float(result))
        filled.append((board, red_to_move, rep, ply, idx, probs, np.float32(z)))
    return {"samples": filled, "result": int(result), "plies": state.ply}


def play_games(net, device="cpu", games=1, seed=0, **kwargs):
    out, stats = [], []
    rng = np.random.default_rng(seed)
    for _ in range(games):
        info = play_game(net, device=device, rng=rng, **kwargs)
        out.extend(info["samples"])
        stats.append((info["result"], info["plies"]))
    return out, stats
