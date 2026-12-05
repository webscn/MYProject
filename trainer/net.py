"""策略/价值网络与 MCTS 适配。

Function: AlphaZero 的 ResNet 双头网络；提供把网络包装成 mcts 需要的 policy_fn。
Caller: selfplay / train / acceptance。

输入 (B,17,10,9)，输出策略 logits (B,8100) 与价值 (B,)∈[-1,1]（当前行动方视角）。
"""

import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np
import torch
import torch.nn as nn
import torch.nn.functional as F

from encoding import CHANNELS, NUM_MOVES, encode_state


class ResidualBlock(nn.Module):
    def __init__(self, channels):
        super().__init__()
        self.conv1 = nn.Conv2d(channels, channels, 3, padding=1, bias=False)
        self.bn1 = nn.BatchNorm2d(channels)
        self.conv2 = nn.Conv2d(channels, channels, 3, padding=1, bias=False)
        self.bn2 = nn.BatchNorm2d(channels)

    def forward(self, x):
        y = F.relu(self.bn1(self.conv1(x)))
        y = self.bn2(self.conv2(y))
        return F.relu(y + x)


class AlphaZeroNet(nn.Module):
    def __init__(self, channels=64, blocks=6, in_channels=CHANNELS):
        super().__init__()
        self.stem = nn.Sequential(
            nn.Conv2d(in_channels, channels, 3, padding=1, bias=False),
            nn.BatchNorm2d(channels),
            nn.ReLU(inplace=True),
        )
        self.tower = nn.Sequential(*[ResidualBlock(channels) for _ in range(blocks)])

        self.policy_conv = nn.Conv2d(channels, 2, 1, bias=False)
        self.policy_bn = nn.BatchNorm2d(2)
        self.policy_fc = nn.Linear(2 * 10 * 9, NUM_MOVES)

        self.value_conv = nn.Conv2d(channels, 1, 1, bias=False)
        self.value_bn = nn.BatchNorm2d(1)
        self.value_fc1 = nn.Linear(10 * 9, 128)
        self.value_fc2 = nn.Linear(128, 1)

        nn.init.zeros_(self.policy_fc.bias)
        nn.init.zeros_(self.value_fc2.bias)

    def forward(self, x):
        x = self.tower(self.stem(x))

        p = F.relu(self.policy_bn(self.policy_conv(x)))
        p = self.policy_fc(p.flatten(1))

        v = F.relu(self.value_bn(self.value_conv(x)))
        v = torch.tanh(self.value_fc2(F.relu(self.value_fc1(v.flatten(1)))))
        return p, v.squeeze(1)


def build_net(channels=64, blocks=6, device="cpu"):
    net = AlphaZeroNet(channels=channels, blocks=blocks).to(device)
    return net


def make_policy_fn(net, device="cpu"):
    """把网络包装成 mcts 需要的 policy_fn(state, moves) -> (priors[8100], value)。"""
    net.eval()

    def policy_fn(state, moves):
        x = encode_state(state)[None]
        with torch.no_grad():
            t = torch.from_numpy(np.ascontiguousarray(x)).to(device)
            logits, value = net(t)
            probs = torch.softmax(logits[0], dim=0).float().cpu().numpy()
        return probs, float(value.item())

    return policy_fn


def dense_pi(indices, probs):
    """稀疏 π（合法着的索引与概率）→ 8100 维稠密向量。"""
    out = np.zeros(NUM_MOVES, dtype=np.float32)
    out[np.asarray(indices, dtype=np.int64)] = np.asarray(probs, dtype=np.float32)
    return out


def collate_batch(samples, device="cpu"):
    """samples: [(board uint8, red bool, rep int, ply int, idx[], prob[], z)]"""
    from encoding import encode

    n = len(samples)
    x = np.zeros((n, CHANNELS, 10, 9), dtype=np.float32)
    pi = np.zeros((n, NUM_MOVES), dtype=np.float32)
    z = np.zeros(n, dtype=np.float32)
    for i, (board, red, rep, ply, idx, prob, value) in enumerate(samples):
        x[i] = encode(board, red, rep, ply)
        pi[i, idx] = prob
        z[i] = value
    return (
        torch.from_numpy(x).to(device),
        torch.from_numpy(pi).to(device),
        torch.from_numpy(z).to(device),
    )
