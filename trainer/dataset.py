"""读取 `preprocess_xqdb.py` 产出的定长样本文件。

只依赖 numpy，torch 留到训练脚本里再包装。

    python dataset.py <样本.bin> --stats

记录格式见同目录 `sample_format.md`：95 字节/条。
"""

import argparse
import sys

import numpy as np

RECORD = np.dtype([
    ("board", "u1", 90),
    ("action", "<u2"),
    ("value", "<i2"),
    ("side", "u1"),
])

RECORD_SIZE = RECORD.itemsize
PLANES = 15
BOARD_ROWS = 10
BOARD_COLS = 9
ACTION_SPACE = 4500

# 平面顺序：0..6 红方 車馬相仕帥炮兵，7..13 黑方，14 行棋方（红=1）
RED_ORDER = (1, 2, 3, 4, 5, 6, 7)
BLACK_ORDER = (8, 9, 10, 11, 12, 13, 14)


def load(path, mode="r"):
    """内存映射读取，返回 numpy 结构化数组。"""
    data = np.memmap(path, dtype=RECORD, mode=mode)
    return data


def count(path):
    import os
    return os.path.getsize(path) // RECORD_SIZE


def to_planes(records):
    """(N,) 结构化数组 -> (N, 15, 10, 9) float32。"""
    boards = records["board"].astype(np.uint8).reshape(-1, BOARD_ROWS, BOARD_COLS)
    sides = records["side"].astype(np.uint8)

    planes = np.empty((boards.shape[0], PLANES, BOARD_ROWS, BOARD_COLS),
                      dtype=np.float32)
    for index, code in enumerate(RED_ORDER):
        planes[:, index] = (boards == code)
    for index, code in enumerate(BLACK_ORDER):
        planes[:, 7 + index] = (boards == code)
    planes[:, 14] = (sides == 0)[:, None, None]
    return planes


def decode_action(action):
    """0..4499 -> (from_row, from_col, to_row, to_col)。"""
    action = np.asarray(action, dtype=np.int32)
    origin = action // 50
    offset = action % 50
    fr, fc = origin // 9, origin % 9
    dr, dc = _OFFSET_TABLE[offset].T
    return fr, fc, fr + dr, fc + dc


def _build_offset_table():
    offsets = []
    for dc in range(1, 9):
        offsets.append((0, dc))
    for dc in range(1, 9):
        offsets.append((0, -dc))
    for dr in range(1, 10):
        offsets.append((dr, 0))
    for dr in range(1, 10):
        offsets.append((-dr, 0))
    offsets.extend([(1, 2), (2, 1), (-1, 2), (-2, 1),
                    (1, -2), (2, -1), (-1, -2), (-2, -1)])
    offsets.extend([(2, 2), (2, -2), (-2, 2), (-2, -2)])
    offsets.extend([(1, 1), (1, -1), (-1, 1), (-1, -1)])
    table = np.array(offsets, dtype=np.int32)
    assert table.shape == (50, 2)
    return table


_OFFSET_TABLE = _build_offset_table()


def value_to_target(value, mode="tanh", scale=600.0):
    """把红方视角的分值转成训练目标。

    tanh    : 有界、对将死饱和，推荐
    linear  : value / 3000 后 clip，边界处梯度截断
    """
    value = np.asarray(value, dtype=np.float32)
    if mode == "tanh":
        return np.tanh(value / scale)
    if mode == "linear":
        return np.clip(value / 3000.0, -1.0, 1.0)
    raise ValueError(f"未知 mode {mode!r}")


def split_indices(total, val_ratio=0.05, seed=0):
    """返回 (train_idx, val_idx)，按样本随机切分。"""
    rng = np.random.default_rng(seed)
    order = rng.permutation(total)
    cut = int(total * (1 - val_ratio))
    return order[:cut], order[cut:]


def iter_batches(path, batch_size=512, shuffle=True, seed=0,
                 value_mode="tanh", dtype=np.float32):
    """按批产出 (planes, action, value)，供训练循环直接使用。"""
    data = load(path)
    total = len(data)
    indices = np.arange(total)
    if shuffle:
        np.random.default_rng(seed).shuffle(indices)

    for start in range(0, total, batch_size):
        batch_index = indices[start:start + batch_size]
        records = data[batch_index]
        planes = to_planes(records).astype(dtype, copy=False)
        action = records["action"].astype(np.int64)
        value = value_to_target(records["value"], value_mode)
        yield planes, action, value


def stats(path, top_actions=10):
    data = load(path)
    total = len(data)
    value = data["value"].astype(np.int32)
    action = data["action"].astype(np.int32)
    side = data["side"]

    print(f"文件      : {path}")
    print(f"样本数    : {total:,}")
    print(f"记录大小  : {RECORD_SIZE} 字节")

    print(f"\n行棋方    : 红 {(side == 0).sum():,} / 黑 {(side == 1).sum():,}")
    print(f"价值均值  : {value.mean():.1f}   标准差 {value.std():.1f}")
    buckets = {
        "红大优 >500": int((value > 500).sum()),
        "红优 200..500": int(((value > 200) & (value <= 500)).sum()),
        "均势 -200..200": int((np.abs(value) <= 200).sum()),
        "黑优 -500..-200": int(((value < -200) & (value >= -500)).sum()),
        "黑大优 <-500": int((value < -500).sum()),
        "将死 |v|>=29000": int((np.abs(value) >= 29000).sum()),
    }
    for name, num in buckets.items():
        print(f"  {name:<18s} {num:>10,}  ({num / total * 100:5.1f}%)")

    print(f"\n动作下标  : {action.min()}..{action.max()}")
    unique, counts = np.unique(action, return_counts=True)
    print(f"不同动作  : {len(unique):,} / {ACTION_SPACE:,} "
          f"({len(unique) / ACTION_SPACE * 100:.1f}% 覆盖)")
    order = np.argsort(counts)[::-1][:top_actions]
    print(f"最常见动作 Top{top_actions}:")
    for i in order:
        fr, fc, tr, tc = decode_action(unique[i])
        print(f"  action={unique[i]:>4d} ({fr},{fc})->({tr},{tc})  {counts[i]:,}")

    origin = action // 50
    rows, cols = origin // 9, origin % 9
    print(f"\n起点分布  : 行 {rows.min()}..{rows.max()}  列 {cols.min()}..{cols.max()}")
    print(f"起点有子  : {int((data['board'][np.arange(total), origin] != 0).sum()):,} / {total:,}")


def main():
    parser = argparse.ArgumentParser(description="训练样本读取与统计")
    parser.add_argument("path", help="样本 .bin 路径")
    parser.add_argument("--stats", action="store_true", help="打印统计")
    parser.add_argument("--batch", type=int, default=0, help="试读一批，打印形状")
    args = parser.parse_args()

    if args.batch:
        for planes, action, value in iter_batches(args.path, batch_size=args.batch):
            print(f"planes {planes.shape} {planes.dtype}")
            print(f"action {action.shape} {action.dtype} 范围 {action.min()}..{action.max()}")
            print(f"value  {value.shape} 范围 {value.min():.3f}..{value.max():.3f}")
            fr, fc, tr, tc = decode_action(action[:3])
            print(f"前三个动作: ({fr[0]},{fc[0]})->({tr[0]},{tc[0]}) "
                  f"({fr[1]},{fc[1]})->({tr[1]},{tc[1]}) "
                  f"({fr[2]},{fc[2]})->({tr[2]},{tc[2]})")
            break
        return 0

    if args.stats:
        stats(args.path)
        return 0

    print(f"样本数: {count(args.path):,}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
