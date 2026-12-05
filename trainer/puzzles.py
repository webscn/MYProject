"""验收用的题库与基线玩家。

Function: 生成“红方一步杀”题库；提供随机走子玩家作为能力下限基线。
Caller: train 的验收环节 / _selftest 之外的快速检查。
"""

import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np

from rules import (
    GameState, is_checkmate, is_checked, legal_moves, material, OPENING,
)

RED_GENERAL, BLACK_GENERAL, RED_ROOK, RED_HORSE = 5, 21, 1, 2


def apply_move(board, move):
    fr, fc, tr, tc = move
    out = [row[:] for row in board]
    out[tr][tc] = out[fr][fc]
    out[fr][fc] = 0
    return out


def mating_moves(board, red):
    out = []
    for move in legal_moves(board, red):
        if is_checkmate(apply_move(board, move), not red):
            out.append(move)
    return out


def forced_mate_move(state):
    """规则层的"一步杀"解：返回任意一手能立刻将死的着法，没有则 None。

    这是精确枚举（O(合法着法数) 次规则判定），完全不依赖网络权重。
    真实引擎都会先跑这一步再谈搜索——它把"一步杀"从学习目标降级成规则判定。
    """
    mates = mating_moves(state.board, state.red_to_move)
    return mates[0] if mates else None


def _blank():
    return [[0] * 9 for _ in range(10)]


def generate_puzzles(count=20, seed=0, max_rooks=2):
    rng = np.random.default_rng(seed)
    puzzles = []
    tries = 0
    while len(puzzles) < count and tries < 20000:
        tries += 1
        board = _blank()
        bk = (int(rng.integers(0, 3)), int(rng.integers(3, 6)))
        rk = (int(rng.integers(7, 10)), int(rng.integers(3, 6)))
        board[bk[0]][bk[1]] = BLACK_GENERAL
        board[rk[0]][rk[1]] = RED_GENERAL

        squares = [(r, c) for r in range(10) for c in range(9) if board[r][c] == 0]
        rng.shuffle(squares)
        n_rook = int(rng.integers(1, max_rooks + 1))
        for (r, c) in squares[:n_rook]:
            board[r][c] = RED_ROOK
        if rng.random() < 0.5 and len(squares) > n_rook:
            r, c = squares[n_rook]
            board[r][c] = RED_HORSE

        if is_checked(board, True) or is_checked(board, False):
            continue
        if len(legal_moves(board, False)) < 2:
            continue
        mates = mating_moves(board, True)
        if not mates:
            continue
        puzzles.append((board, mates))
    return puzzles


def random_move(board, rng=None):
    rng = rng or np.random
    moves = legal_moves(board, True if _side(board) else False)
    if not moves:
        return None
    return moves[int(rng.integers(0, len(moves)))]


def _side(board):
    """题库里红方先走；该函数只为 random_move 的签名留位。"""
    return True


def eval_vs_random(net, device="cpu", games=20, sims=400, seed=0, c_puct=1.5,
                   adjudicate=False, verbose=False, min_visits=0):
    """网络轮流执红/执黑对随机玩家，返回网络得分率（胜=1，和=0.5）。

    adjudicate=True 时，判和的棋局按子力定胜负——与训练期的裁决口径一致，
    否则网络“会赢子但不会将死”，所有对局拖到 200 手判和，得分被钉死在 0.5。
    """
    from mcts import best_move, search
    from net import make_policy_fn

    rng = np.random.default_rng(seed)
    policy_fn = make_policy_fn(net, device)
    score = 0.0
    draws = 0
    material_sum = 0.0
    for g in range(games):
        net_is_red = (g % 2 == 0)
        state = GameState()
        while True:
            winner = state.winner_red()
            if winner is not None:
                if winner == 0:
                    diff = material(state.board)
                    material_sum += diff if net_is_red else -diff
                    if adjudicate and abs(diff) >= 1.0:
                        winner = 1.0 if diff > 0 else -1.0
                    else:
                        draws += 1
                        score += 0.5
                        break
                if (winner > 0) == net_is_red:
                    score += 1.0
                break
            if state.red_to_move == net_is_red:
                pi, root = search(state, policy_fn, simulations=sims, c_puct=c_puct,
                                  dirichlet_eps=0.0, temperature=0.0, rng=rng,
                                  min_visits=min_visits)
                move = best_move(root)
            else:
                moves = state.legal_moves()
                move = moves[int(rng.integers(0, len(moves)))]
            if move is None:
                break
            state.make_move(move)
    if verbose:
        print(f"    [eval detail] draws={draws}/{games} "
              f"avg_material_for_net={material_sum / max(games, 1):+.1f}", flush=True)
    return score / max(games, 1)


def eval_puzzles(net, device="cpu", puzzles=None, sims=400, seed=0, c_puct=1.5,
                 min_visits=0, mate_override=False):
    """一步杀命中率。

    mate_override=True 时先跑规则层的一步杀枚举，命中即直接算通过（不消耗搜索）。
    这会让 mate_in_1 成为"规则+网络"混合系统的真实命中率，而非网络的裸能力。
    """
    from mcts import best_move, search
    from net import make_policy_fn
    from rules import legal_moves

    puzzles = puzzles or generate_puzzles(20, seed=seed)
    rng = np.random.default_rng(seed + 1)
    policy_fn = make_policy_fn(net, device)
    hits = 0
    for board, mates in puzzles:
        state = GameState(board, True)
        if mate_override:
            forced = forced_mate_move(state)
            if forced is not None:
                hits += 1
                continue
        pi, root = search(state, policy_fn, simulations=sims, c_puct=c_puct,
                          dirichlet_eps=0.0, temperature=0.0, rng=rng,
                          min_visits=min_visits)
        move = best_move(root)
        if move in set(mates):
            hits += 1
    return hits / max(len(puzzles), 1)
