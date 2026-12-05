"""MCTS（AlphaZero 版 PUCT）。

Function: 给定局面与策略/价值函数，跑 N 次模拟并返回根节点的访问分布 π。
Caller: 自对弈（采样走子）与评估（取最大).

符号约定（最容易写错的地方）：
    Node.W 存的是“该节点行动方视角”的价值累加。
    子节点的 W 是子节点行动方（也就是父的对手）视角，因此父在选择子节点时用 -child.W/child.N。
    回传时 _simulate 返回本节点视角的 v，调用方对返回值取负交给父节点。
"""

import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import math

import numpy as np

from encoding import NUM_MOVES, move_to_index, normalise_priors


class Node:
    __slots__ = ("parent", "move", "prior", "children", "N", "W",
                 "expanded", "terminal_value", "leaf_value")

    def __init__(self, parent, move, prior=0.0):
        self.parent = parent
        self.move = move
        self.prior = prior
        self.children = {}
        self.N = 0
        self.W = 0.0
        self.expanded = False
        self.terminal_value = None
        self.leaf_value = 0.0

    def q(self):
        return self.W / self.N if self.N else 0.0


def _expand(node, state, policy_fn):
    if node.expanded:
        return
    node.expanded = True

    moves = state.legal_moves()
    if not moves:
        node.terminal_value = -1.0
        return
    if state.is_draw():
        node.terminal_value = 0.0
        return

    indices = np.array([move_to_index(m) for m in moves], dtype=np.int64)
    priors, value = policy_fn(state, moves)
    edge = normalise_priors(priors, indices)
    node.leaf_value = float(value)
    for move in moves:
        node.children[move] = Node(node, move, float(edge[move_to_index(move)]))


def _select(node, c_puct, min_visits=0):
    # 根节点保底访问：PUCT 的访问数正比于先验，先验低于 1/N 的着法一次都轮不到，
    # 而“一步终结”恰恰必须先被访问才能暴露终局奖励。保底只作用于根节点。
    if min_visits > 0 and node.parent is None:
        under = [(move, child) for move, child in node.children.items()
                 if child.N < min_visits]
        if under:
            return min(under, key=lambda kv: (kv[1].N, -kv[1].prior))
    sqrt_n = math.sqrt(max(node.N, 1))
    best_move, best_child, best_score = None, None, -1e18
    for move, child in node.children.items():
        q = -child.q()
        u = c_puct * child.prior * sqrt_n / (1.0 + child.N)
        score = q + u
        if score > best_score:
            best_move, best_child, best_score = move, child, score
    return best_move, best_child


def _simulate(state, node, policy_fn, c_puct, min_visits=0):
    if not node.expanded:
        _expand(node, state, policy_fn)
        value = node.terminal_value if node.terminal_value is not None else node.leaf_value
        node.N += 1
        node.W += value
        return value

    if node.terminal_value is not None:
        value = node.terminal_value
    else:
        move, child = _select(node, c_puct, min_visits)
        state.make_move(move)
        value = -_simulate(state, child, policy_fn, c_puct, min_visits)
        state.undo_move()

    node.N += 1
    node.W += value
    return value


def add_dirichlet_noise(node, alpha=0.3, eps=0.25, rng=None):
    if not node.children:
        return
    rng = rng or np.random
    n = len(node.children)
    noise = rng.dirichlet([alpha] * n)
    for (move, child), z in zip(node.children.items(), noise):
        child.prior = (1.0 - eps) * child.prior + eps * float(z)


def visits_to_pi(node, temperature=1.0):
    pi = np.zeros(NUM_MOVES, dtype=np.float64)
    if not node.children:
        return pi
    moves = list(node.children.keys())
    counts = np.array([node.children[m].N for m in moves], dtype=np.float64)
    if counts.sum() <= 0:
        return pi
    if temperature <= 1e-3:
        best = counts.max()
        picked = [m for m in moves if node.children[m].N == best]
        weight = 1.0 / len(picked)
        pi[[move_to_index(m) for m in picked]] = weight
        return pi
    counts = counts ** (1.0 / temperature)
    counts /= counts.sum()
    pi[[move_to_index(m) for m in moves]] = counts
    return pi


def search(state, policy_fn, simulations=200, c_puct=1.5,
           dirichlet_alpha=0.3, dirichlet_eps=0.25, temperature=1.0, rng=None,
           min_visits=0):
    """min_visits>0：根节点每个合法着法至少被访问这么多次（默认 0 = 原行为）。

    用于评估/实战：训练期不开（250 次模拟里保底会吃掉过多预算）。
    """
    root = Node(None, None)
    _expand(root, state, policy_fn)
    if root.children and dirichlet_eps > 0:
        add_dirichlet_noise(root, dirichlet_alpha, dirichlet_eps, rng)
    for _ in range(simulations):
        _simulate(state, root, policy_fn, c_puct, min_visits)
    return visits_to_pi(root, temperature), root


def best_move(root):
    if not root.children:
        return None
    return max(root.children.items(), key=lambda kv: kv[1].N)[0]


def sample_move(pi, rng=None):
    rng = rng or np.random
    total = pi.sum()
    if total <= 0:
        return None
    idx = rng.choice(len(pi), p=pi / total)
    from encoding import index_to_move
    return index_to_move(idx)
