"""Function: 训练策略价值网（AlphaZero 风格残差塔 + 4500 维策略头 + 标量价值头）。

网络结构与 Java 侧手写前向严格对齐：
    stem conv3x3 15->C, BN, ReLU
    4 x (conv3x3 C->C, BN, ReLU, conv3x3 C->C, BN, 残差相加, ReLU)
    policy: conv1x1 C->16, BN, ReLU, flatten(1440), Linear(1440->4500)
    value : conv1x1 C->16, BN, ReLU, flatten(1440), Linear(1440->1), tanh

价值标签用 Pikafish 搜索分（样本里的 value 字段，红方视角），归一化 tanh(v/600)。
不要改用胜负结果 z：那会把 MSE 从 0.06 拉到 1.2。

导出时把 BN 折进前一层卷积，Java 只做 conv/linear/relu/add 四个算子。
双头权重版本 2（多两个张量）；`--policy-only` 仍导出旧版版本 1。

用法示例：
    python trainer/train_policy.py --train D:\\xq_work\\preprocessed\\train_mg.bin ^
        --val D:\\xq_work\\preprocessed\\val_mg.bin --epochs 1 --batch 512 --lr 2e-3 ^
        --out _work\\checkpoints\\policy_v3.bin
"""
from __future__ import annotations

import argparse
import json
import os
import struct
import time

import numpy as np
import torch
import torch.nn as nn
import torch.nn.functional as F

import dataset

MAGIC = b"XQNW"
VERSION_POLICY_ONLY = 1
VERSION_DUAL = 2
BOARD_ROWS = 10
BOARD_COLS = 9
INPUT_PLANES = 15
ACTION_SPACE = 4500


class ResidualBlock(nn.Module):
    def __init__(self, channels: int) -> None:
        super().__init__()
        self.conv1 = nn.Conv2d(channels, channels, 3, padding=1, bias=False)
        self.bn1 = nn.BatchNorm2d(channels)
        self.conv2 = nn.Conv2d(channels, channels, 3, padding=1, bias=False)
        self.bn2 = nn.BatchNorm2d(channels)

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        out = F.relu(self.bn1(self.conv1(x)))
        out = self.bn2(self.conv2(out))
        return F.relu(x + out)


class PolicyNet(nn.Module):
    def __init__(self, channels: int = 32, blocks: int = 4,
                 action_space: int = ACTION_SPACE, dual_head: bool = True) -> None:
        super().__init__()
        self.dual_head = dual_head
        self.stem_conv = nn.Conv2d(INPUT_PLANES, channels, 3, padding=1, bias=False)
        self.stem_bn = nn.BatchNorm2d(channels)
        self.blocks = nn.ModuleList([ResidualBlock(channels) for _ in range(blocks)])
        self.head_conv = nn.Conv2d(channels, 16, 1, bias=False)
        self.head_bn = nn.BatchNorm2d(16)
        self.head_linear = nn.Linear(16 * BOARD_ROWS * BOARD_COLS, action_space)
        if dual_head:
            self.value_conv = nn.Conv2d(channels, 16, 1, bias=False)
            self.value_bn = nn.BatchNorm2d(16)
            self.value_linear = nn.Linear(16 * BOARD_ROWS * BOARD_COLS, 1)

    def tower(self, x: torch.Tensor) -> torch.Tensor:
        out = F.relu(self.stem_bn(self.stem_conv(x)))
        for block in self.blocks:
            out = block(out)
        return out

    def forward(self, x: torch.Tensor) -> tuple[torch.Tensor, torch.Tensor | None]:
        out = self.tower(x)
        policy = F.relu(self.head_bn(self.head_conv(out)))
        logits = self.head_linear(policy.flatten(1))
        if not self.dual_head:
            return logits, None
        value = F.relu(self.value_bn(self.value_conv(out)))
        score = torch.tanh(self.value_linear(value.flatten(1))).squeeze(-1)
        return logits, score


def fold_conv_bn(conv: nn.Conv2d, bn: nn.BatchNorm2d) -> tuple[np.ndarray, np.ndarray]:
    """把 BatchNorm 折进卷积：W' = W * gamma/sigma，b' = (0 - mean) * gamma/sigma + beta。"""
    weight = conv.weight.detach().cpu().numpy().astype(np.float32)
    gamma = bn.weight.detach().cpu().numpy().astype(np.float32)
    beta = bn.bias.detach().cpu().numpy().astype(np.float32)
    mean = bn.running_mean.detach().cpu().numpy().astype(np.float32)
    var = bn.running_var.detach().cpu().numpy().astype(np.float32)
    eps = float(bn.eps)
    scale = gamma / np.sqrt(var + eps)
    folded_w = weight * scale.reshape((-1,) + (1,) * (weight.ndim - 1))
    folded_b = beta - mean * scale
    return folded_w, folded_b


def export_binary(model: PolicyNet, path: str) -> None:
    """按固定顺序导出张量：stem -> 残差块 conv1/conv2 -> 策略头 -> [价值头]。"""
    tensors: list[tuple[np.ndarray, np.ndarray]] = []
    tensors.append(fold_conv_bn(model.stem_conv, model.stem_bn))
    for block in model.blocks:
        tensors.append(fold_conv_bn(block.conv1, block.bn1))
        tensors.append(fold_conv_bn(block.conv2, block.bn2))
    tensors.append(fold_conv_bn(model.head_conv, model.head_bn))
    tensors.append((model.head_linear.weight.detach().cpu().numpy().astype(np.float32),
                    model.head_linear.bias.detach().cpu().numpy().astype(np.float32)))
    if model.dual_head:
        tensors.append(fold_conv_bn(model.value_conv, model.value_bn))
        tensors.append((model.value_linear.weight.detach().cpu().numpy().astype(np.float32),
                        model.value_linear.bias.detach().cpu().numpy().astype(np.float32)))

    version = VERSION_DUAL if model.dual_head else VERSION_POLICY_ONLY
    os.makedirs(os.path.dirname(os.path.abspath(path)) or ".", exist_ok=True)
    with open(path, "wb") as handle:
        handle.write(MAGIC)
        handle.write(struct.pack("<ii", version, len(tensors)))
        for weight, bias in tensors:
            weight = np.ascontiguousarray(weight, dtype=np.float32)
            bias = np.ascontiguousarray(bias, dtype=np.float32)
            handle.write(struct.pack("<i", weight.ndim))
            handle.write(struct.pack("<" + "i" * weight.ndim, *weight.shape))
            handle.write(weight.tobytes())
            handle.write(bias.tobytes())
    size = os.path.getsize(path)
    print(f"导出 {path}：版本 {version}，{len(tensors)} 个张量，{size/1024/1024:.2f} MB")


def evaluate(model: PolicyNet, x: np.ndarray, y: np.ndarray, values: np.ndarray,
             batch: int, device: torch.device) -> tuple[float, float, float]:
    model.eval()
    correct = 0
    total = 0
    loss_sum = 0.0
    mse_sum = 0.0
    with torch.no_grad():
        for start in range(0, len(y), batch):
            stop = min(start + batch, len(y))
            inputs = torch.from_numpy(x[start:stop]).to(device)
            targets = torch.from_numpy(y[start:stop]).to(device)
            logits, score = model(inputs)
            loss_sum += float(F.cross_entropy(logits, targets, reduction="sum").item())
            correct += int((logits.argmax(1) == targets).sum().item())
            if score is not None:
                label = torch.from_numpy(values[start:stop]).to(device)
                mse_sum += float(((score - label) ** 2).sum().item())
            total += stop - start
    model.train()
    return (loss_sum / max(total, 1), correct / max(total, 1),
            mse_sum / max(total, 1))


def main() -> None:
    parser = argparse.ArgumentParser(description="训练象棋策略价值网")
    parser.add_argument("--train", required=True)
    parser.add_argument("--val", default="")
    parser.add_argument("--epochs", type=float, default=1.0)
    parser.add_argument("--batch", type=int, default=512)
    parser.add_argument("--lr", type=float, default=2e-3)
    parser.add_argument("--channels", type=int, default=32)
    parser.add_argument("--blocks", type=int, default=4)
    parser.add_argument("--max-train", type=int, default=0)
    parser.add_argument("--value-weight", type=float, default=1.0)
    parser.add_argument("--value-scale", type=float, default=600.0)
    parser.add_argument("--policy-only", action="store_true", help="训练旧版纯策略网（版本 1）")
    parser.add_argument("--out", required=True)
    parser.add_argument("--threads", type=int, default=8)
    args = parser.parse_args()

    torch.set_num_threads(args.threads)
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    print(f"设备: {device}  通道: {args.channels}  残差块: {args.blocks}  "
          f"双头: {not args.policy_only}")

    records = dataset.load(args.train)
    total = len(records)
    if args.max_train > 0:
        total = min(args.max_train, total)
    print(f"训练样本: {total:,}  (memmap 总行数 {len(records):,})")

    val_x = val_y = val_v = None
    if args.val:
        val_records = dataset.load(args.val)
        if len(val_records) > 200_000:
            val_records = val_records[:: max(1, len(val_records) // 200_000)]
        val_x = dataset.to_planes(val_records)
        val_y = val_records["action"].astype(np.int64)
        val_v = dataset.value_to_target(val_records["value"], scale=args.value_scale)
        print(f"验证样本: {len(val_y):,}")

    model = PolicyNet(args.channels, args.blocks, dual_head=not args.policy_only).to(device)
    parameter_count = sum(p.numel() for p in model.parameters())
    print(f"参数量: {parameter_count:,}")

    optimizer = torch.optim.Adam(model.parameters(), lr=args.lr, weight_decay=1e-4)
    steps_per_epoch = max(1, int(np.ceil(total / args.batch)))
    total_steps = max(1, int(np.ceil(steps_per_epoch * args.epochs)))
    scheduler = torch.optim.lr_scheduler.CosineAnnealingLR(optimizer, T_max=total_steps)

    # 大文件整份编码会爆内存，只能在批内编码
    order = np.arange(total)
    step = 0
    started = time.time()
    for start in range(0, total, args.batch):
        if step >= total_steps:
            break
        stop = min(start + args.batch, total)
        chunk = records[order[start:stop]]
        inputs = torch.from_numpy(dataset.to_planes(chunk)).to(device)
        targets = torch.from_numpy(chunk["action"].astype(np.int64)).to(device)
        logits, score = model(inputs)
        loss = F.cross_entropy(logits, targets)
        if score is not None:
            label = torch.from_numpy(dataset.value_to_target(
                chunk["value"], scale=args.value_scale)).to(device)
            loss = loss + args.value_weight * F.mse_loss(score, label)

        optimizer.zero_grad(set_to_none=True)
        loss.backward()
        torch.nn.utils.clip_grad_norm_(model.parameters(), 5.0)
        optimizer.step()
        scheduler.step()
        step += 1

        if step % 50 == 0 or step == 1:
            elapsed = time.time() - started
            rate = step / max(elapsed, 1e-6)
            print(f"step {step}/{total_steps}  loss {loss.detach().item():.3f}  "
                  f"lr {scheduler.get_last_lr()[0]:.2e}  {rate:.1f} step/s", flush=True)
        if stop >= total:
            break

    print(f"训练结束，耗时 {time.time() - started:.1f}s")

    if val_x is not None:
        val_loss, val_acc, val_mse = evaluate(model, val_x, val_y, val_v, args.batch, device)
        print(f"验证 loss {val_loss:.3f}  top1 {val_acc*100:.2f}%  value MSE {val_mse:.4f}")

    export_binary(model, args.out)

    manifest_path = args.out + ".json"
    with open(manifest_path, "w", encoding="utf-8") as handle:
        json.dump({
            "channels": args.channels,
            "blocks": args.blocks,
            "action_space": ACTION_SPACE,
            "input_planes": INPUT_PLANES,
            "dual_head": not args.policy_only,
            "value_weight": args.value_weight,
            "value_scale": args.value_scale,
            "train_samples": int(total),
            "parameters": int(parameter_count),
            "epochs": args.epochs,
            "batch": args.batch,
            "lr": args.lr,
        }, handle, ensure_ascii=False, indent=2)
    print(f"清单: {manifest_path}")


if __name__ == "__main__":
    main()
