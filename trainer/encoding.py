"""局面编码、走法索引与合法走法掩码。

Function: (10,9) 棋盘 ↔ (17,10,9) 张量；走法 ↔ 0..8099 的整数；合法掩码。
Caller: mcts / net / 训练管线。

通道约定
    0-6   红方 車馬象士將炮兵
    7-13  黑方 相同顺序
    14    轮到谁走（红=1）
    15    当前局面已重复次数 / 3（截断到 1）
    16    已走走数 / MAX_PLY
走法索引：idx = (fr*9 + fc) * 90 + (tr*9 + tc)，共 8100 个。
"""

import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np

from rules import (
    ADVISOR, CANNON, ELEPHANT, GENERAL, HORSE, MAX_PLY, PAWN, ROOK,
    color_of, legal_moves, type_of,
)

CHANNELS = 17
NUM_MOVES = 90 * 90
PLANE = {ROOK: 0, HORSE: 1, ELEPHANT: 2, ADVISOR: 3, GENERAL: 4, CANNON: 5, PAWN: 6}


def move_to_index(move):
    fr, fc, tr, tc = move
    return (fr * 9 + fc) * 90 + (tr * 9 + tc)


def index_to_move(index):
    src, dst = divmod(int(index), 90)
    return src // 9, src % 9, dst // 9, dst % 9


def encode(board, red_to_move, rep_count=1, ply=0, dtype=np.float32):
    x = np.zeros((CHANNELS, 10, 9), dtype=dtype)
    for r in range(10):
        row = board[r]
        for c in range(9):
            pid = row[c]
            if pid == 0:
                continue
            plane = PLANE[type_of(pid)] + (0 if color_of(pid) else 7)
            x[plane, r, c] = 1.0
    if red_to_move:
        x[14, :, :] = 1.0
    x[15, :, :] = min(rep_count, 3) / 3.0
    x[16, :, :] = min(ply, MAX_PLY) / float(MAX_PLY)
    return x


def encode_state(state):
    key = state.key()
    rep = state._rep.get(key, 1)
    return encode(state.board, state.red_to_move, rep, state.ply)


def legal_mask(board, red):
    mask = np.zeros(NUM_MOVES, dtype=np.bool_)
    for move in legal_moves(board, red):
        mask[move_to_index(move)] = True
    return mask


def legal_indices(board, red):
    indices = np.flatnonzero(legal_mask(board, red))
    return indices.astype(np.int32)


def normalise_priors(priors, indices):
    """把网络输出的 logits/概率按合法走法截取并归一，非法位置恒为 0。"""
    out = np.zeros(NUM_MOVES, dtype=np.float64)
    picked = np.asarray(priors, dtype=np.float64)[indices]
    picked = np.clip(picked, 0.0, None)
    total = picked.sum()
    if total <= 0:
        picked = np.full(len(indices), 1.0 / max(len(indices), 1))
    else:
        picked = picked / total
    out[indices] = picked
    return out
