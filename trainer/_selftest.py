"""trainer 自测：规则、编码、MCTS 三条硬断言。

Function: 不开网络也能跑的回归测试，防止规则/编码/搜索悄悄漂移。
Caller: 手工执行 `python trainer/_selftest.py <venv python>`。
"""

import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np

from encoding import NUM_MOVES, encode, legal_indices, move_to_index, index_to_move
from mcts import best_move, search
from rules import (
    GameState, OPENING, can_reach, is_checkmate, is_checked, is_legal,
    is_stalemate, legal_moves,
)

ok = True


def check(name, got, want):
    global ok
    good = got == want
    ok = ok and good
    print(("  OK   " if good else "  FAIL ") + name + "  got=%r want=%r" % (got, want))


def board_from(spec):
    board = [[0] * 9 for _ in range(10)]
    for (r, c, pid) in spec:
        board[r][c] = pid
    return board


print("[1] 开局走法数")
start = [row[:] for row in OPENING]
red_moves = legal_moves(start, True)
black_moves = legal_moves(start, False)
check("红方开局合法着", len(red_moves), 44)
check("黑方开局合法着", len(black_moves), 44)
check("开局未被将军", is_checked(start, True), False)
check("开局不可吃自家子", can_reach(start, 9, 0, 9, 1), False)

print("[2] 将死 / 困毙")
mate = board_from([
    (0, 4, 21),                      # 黑將
    (1, 3, 1), (1, 5, 9),            # 红車封两条横线
    (5, 4, 1),                       # 红車照将（(1,3) 与 (1,5) 之间空，故另用一車）
    (9, 3, 5),                       # 红帥
])
# 上面 (5,4) 与 (0,4) 同列、中间无子 → 黑被将军
check("将死局面: 黑被将军", is_checked(mate, False), True)
check("将死局面: 黑将死", is_checkmate(mate, False), True)
check("将死局面: 红未死", is_checkmate(mate, True), False)

stale = board_from([
    (0, 3, 21),                      # 黑將（第 3 列，避免与红帥照面）
    (7, 3, 17), (7, 5, 25),          # 黑車封 (9,3) 与 (9,5)
    (8, 0, 17),                      # 黑車封 (8,4)
    (9, 4, 5),                       # 红帥
])
check("困毙局面: 红未被将军", is_checked(stale, True), False)
check("困毙局面: 红困毙", is_stalemate(stale, True), True)

print("[3] 自将禁手与牵制")
blocked = board_from([
    (0, 0, 21),                      # 黑將
    (5, 3, 17),                      # 黑車沿第 3 列将军
    (9, 3, 5),                       # 红帥
    (6, 0, 1),                       # 红車
])
check("将军中", is_checked(blocked, True), True)
check("垫将 合法", is_legal(blocked, 6, 0, 6, 3), True)
check("不垫将 非法", is_legal(blocked, 6, 0, 6, 1), False)
check("帅出列 合法", is_legal(blocked, 9, 3, 9, 4), True)
check("帅沿线逃 非法", is_legal(blocked, 9, 3, 8, 3), False)

pin = board_from([
    (0, 0, 21),
    (2, 4, 17),                      # 黑車沿第 4 列
    (5, 4, 1),                       # 红車 被牵制在中间
    (9, 4, 5),                       # 红帥
])
check("牵制: 红未被将军", is_checked(pin, True), False)
check("牵制: 侧移暴露帅 非法", is_legal(pin, 5, 4, 5, 0), False)
check("牵制: 沿线移动 合法", is_legal(pin, 5, 4, 4, 4), True)

print("[4] 编码")
state = GameState()
x = encode(state.board, True)
check("张量形状", x.shape, (17, 10, 9))
check("通道求和(棋子数)", float(x[:14].sum()), 32.0)
check("红先标志", float(x[14, 0, 0]), 1.0)
idx = move_to_index((9, 0, 8, 0))
check("索引往返", index_to_move(idx), (9, 0, 8, 0))
check("走法空间", NUM_MOVES, 8100)
li = legal_indices(start, True)
check("合法索引数", len(li), 44)

print("[5] MCTS")
rng = np.random.default_rng(0)
indices = legal_indices(start, True)


def uniform_policy(st, moves):
    priors = np.zeros(NUM_MOVES)
    ids = [move_to_index(m) for m in moves]
    priors[ids] = 1.0 / len(ids)
    return priors, 0.0


pi, root = search(GameState(), uniform_policy, simulations=200, dirichlet_eps=0.0, rng=rng)
check("根访问数", root.N, 200)
check("π 归一", round(float(pi.sum()), 6), 1.0)
check("π 只落在合法着", bool(np.all(pi[~np.isin(np.arange(NUM_MOVES), indices)] == 0)), True)
check("根子节点数", len(root.children), 44)
check("best_move 合法", best_move(root) in set(legal_moves(start, True)), True)
check("访问最多的子节点有访问", root.children[best_move(root)].N > 0, True)

print("[6] 重复局面判和")
rep = GameState()
for _ in range(2):
    rep.make_move((9, 1, 7, 2))
    rep.make_move((0, 1, 2, 2))
    rep.make_move((7, 2, 9, 1))
    rep.make_move((2, 2, 0, 1))
check("三次重复判和", rep.winner_red(), 0.0)

print("[7] 回传符号（一步杀必须被找到）")
mio = board_from([
    (0, 4, 21),                      # 黑將
    (1, 3, 1), (1, 5, 9),            # 红車封 (0,3)/(0,5)/(1,4)
    (5, 0, 1),                       # 红車：平到 (5,4) 即照将
    (9, 3, 5),                       # 红帥
])
after = [row[:] for row in mio]
after[5][4], after[5][0] = after[5][0], 0
check("一步杀: 走完确为将死", is_checkmate(after, False), True)


def mating_moves(board, red):
    out = set()
    for mv in legal_moves(board, red):
        b = [row[:] for row in board]
        b[mv[2]][mv[3]] = b[mv[0]][mv[1]]
        b[mv[0]][mv[1]] = 0
        if is_checkmate(b, not red):
            out.add(mv)
    return out


mating = mating_moves(mio, True)
check("一步杀: 存在杀着", (5, 0, 5, 4) in mating, True)
pi7, root7 = search(GameState(mio, True), uniform_policy, simulations=400, dirichlet_eps=0.0, rng=rng)
chosen = best_move(root7)
check("一步杀: 搜索选到杀着", chosen in mating, True)
check("一步杀: 杀着 Q 为正", -root7.children[chosen].q() > 0.9, True)
print()
print("RESULT: " + ("ALL PASS" if ok else "FAILED"))
sys.exit(0 if ok else 1)
