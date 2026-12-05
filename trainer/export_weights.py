"""把训练好的 .pt 权重导成 Java 可读的二进制 + 对拍基准。

Function: checkpoints_r9/iter0006.pt -> ai/model.bin（fp32 顺序张量）+ ai/golden.txt。
Caller: 一次性工具，只在本机跑，不进游戏、不进仓库。

二进制布局（小端 float32，按序排列）：
    int32 magic = 0x4E414931 ("NAI1")
    int32 channels, int32 blocks, int32 numMoves
    stem_conv_w [channels][17][3][3]
    for i in blocks: conv1_w [c][c][3][3], bn1[4][c], conv2_w [c][c][3][3], bn2[4][c]
    policy_conv_w [2][c][1][1], policy_bn[4][2], policy_fc_w [numMoves][180], policy_fc_b [numMoves]
    value_conv_w [1][c][1][1], value_bn[4][1],
    value_fc1_w [128][90], value_fc1_b [128], value_fc2_w [1][128], value_fc2_b [1]
BN 四元组顺序：weight, bias, running_mean, running_var。
"""

import argparse
import os
import struct
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np
import torch

import encoding
from encoding import CHANNELS, NUM_MOVES, encode
from net import build_net
from rules import OPENING

MAGIC = 0x4E414931


def load_net(path, device="cpu"):
    state = torch.load(path, map_location=device, weights_only=False)
    net = build_net(channels=state.get("channels", 64), blocks=state.get("blocks", 6), device=device)
    net.load_state_dict(state["net"])
    net.eval()
    return net, state


def raw(state, key):
    return state[key].detach().to(torch.float32).cpu().numpy().reshape(-1)


def bn_block(state, prefix):
    return [
        raw(state, prefix + ".weight"),
        raw(state, prefix + ".bias"),
        raw(state, prefix + ".running_mean"),
        raw(state, prefix + ".running_var"),
    ]


def export_bin(net, out_path):
    state = net.state_dict()
    blocks = len(net.tower)
    channels = net.stem[0].out_channels
    pieces = []

    pieces.append(raw(state, "stem.0.weight"))
    pieces.extend(bn_block(state, "stem.1"))
    for i in range(blocks):
        pieces.append(raw(state, "tower.%d.conv1.weight" % i))
        pieces.extend(bn_block(state, "tower.%d.bn1" % i))
        pieces.append(raw(state, "tower.%d.conv2.weight" % i))
        pieces.extend(bn_block(state, "tower.%d.bn2" % i))
    pieces.append(raw(state, "policy_conv.weight"))
    pieces.extend(bn_block(state, "policy_bn"))
    pieces.append(raw(state, "policy_fc.weight"))
    pieces.append(raw(state, "policy_fc.bias"))
    pieces.append(raw(state, "value_conv.weight"))
    pieces.extend(bn_block(state, "value_bn"))
    pieces.append(raw(state, "value_fc1.weight"))
    pieces.append(raw(state, "value_fc1.bias"))
    pieces.append(raw(state, "value_fc2.weight"))
    pieces.append(raw(state, "value_fc2.bias"))

    total = 0
    with open(out_path, "wb") as f:
        f.write(struct.pack("<4i", MAGIC, channels, blocks, NUM_MOVES))
        for arr in pieces:
            f.write(arr.astype("<f4").tobytes())
            total += arr.size
    file_size = os.path.getsize(out_path)
    print("写出 %s：%d 个 float，%d 字节（%.2f MB），%d 段" % (
        out_path, total, file_size, file_size / 1048576.0, len(pieces)))
    expect = 16 + total * 4
    assert file_size == expect, "文件大小自检失败：%d != %d" % (file_size, expect)
    return total


def golden_positions(net, count=2):
    """用开局 + 两个自然局面做对拍基准。"""
    boards = []
    boards.append((np.array(OPENING, dtype=np.int8), True, 1, 0))

    # 走后几步的中间局面：红边兵前进、黑炮平移，形状全连通便于暴露索引错误
    b = np.array(OPENING, dtype=np.int8)
    b[6][0] = 0
    b[5][0] = 12
    b[2][7] = 0
    b[4][7] = 27
    boards.append((b, False, 1, 2))

    out = []
    for board, red, rep, ply in boards[:count]:
        x = encode(board, red, rep, ply)
        with torch.no_grad():
            t = torch.from_numpy(np.ascontiguousarray(x[None]))
            logits, value = net(t)
            logits = logits[0].cpu().numpy()
            value = float(value.item())
        out.append((board, red, rep, ply, value, logits))
    return out


def write_golden(net, out_path):
    rows = golden_positions(net)
    with open(out_path, "w", encoding="utf-8", newline="\n") as f:
        for k, (board, red, rep, ply, value, logits) in enumerate(rows):
            f.write("POS %d\n" % k)
            f.write("BOARD\n")
            for r in range(10):
                f.write(" ".join(str(int(v)) for v in board[r]) + "\n")
            f.write("TURN %d\n" % (1 if red else 0))
            f.write("REP %d\n" % rep)
            f.write("PLY %d\n" % ply)
            f.write("VALUE %.9g\n" % value)
            f.write("LOGITS %d\n" % NUM_MOVES)
            for i in range(0, NUM_MOVES, 90):
                f.write(" ".join("%.9g" % float(v) for v in logits[i:i + 90]) + "\n")
            f.write("END\n")
    print("写出 %s：%d 个局面，每局面 %d 维 logits + 1 个 value" % (out_path, len(rows), NUM_MOVES))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--ckpt", default=os.path.join("trainer", "checkpoints_r9", "iter0006.pt"))
    ap.add_argument("--out-bin", default=os.path.join("ai", "model.bin"))
    ap.add_argument("--out-golden", default=os.path.join("ai", "golden.txt"))
    ap.add_argument("--device", default="cpu")
    args = ap.parse_args()

    net, state = load_net(args.ckpt, args.device)
    print("载入 %s：iter=%s channels=%s blocks=%s 参数 %d" % (
        args.ckpt, state.get("iter"), state.get("channels"), state.get("blocks"),
        sum(p.numel() for p in net.parameters())))

    os.makedirs(os.path.dirname(args.out_bin) or ".", exist_ok=True)
    export_bin(net, args.out_bin)
    write_golden(net, args.out_golden)


if __name__ == "__main__":
    main()
