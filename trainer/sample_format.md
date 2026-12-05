# 训练样本二进制格式（v1）

由 `trainer/preprocess_xqdb.py` 生成。每个样本定长 **95 字节**，整个文件是一条定长记录流，
第 `i` 条样本位于文件偏移 `i * 95`。

```
偏移  长度  类型      含义
0     90    uint8[90] 棋盘，行优先 r0..r9，每行 c0..c8
90     2    uint16    动作下标 0..4499（小端）
92     2    int16     局面分，单位为"分"（1 分 = 0.01 兵），红方视角（小端）
94     1    uint8     行棋方：0 红，1 黑
```

小端、无对齐填充、无文件头。校验和与统计信息在同名 `.json` 清单里。

## 棋盘编码

`0` 为空格，`1..7` 为红方，`8..14` 为黑方：

| 码 | 红 | 码 | 黑 |
|---|---|---|---|
| 1 | 車 | 8 | 車 |
| 2 | 馬 | 9 | 馬 |
| 3 | 相 | 10 | 象 |
| 4 | 仕 | 11 | 士 |
| 5 | 帥 | 12 | 將 |
| 6 | 炮 | 13 | 炮 |
| 7 | 兵 | 14 | 卒 |

坐标约定与项目一致：`r = 0` 是黑方底线（上方），`r = 9` 是红方底线（下方）。
**不需要上下翻转。**

### 与项目内部 id 的换算

`src/chess/PieceGlyphs.java` 用 1..32 区分每一枚具体棋子：

```java
int type = pieceId <= 16 ? redTypeOf(pieceId) : blackTypeOf(pieceId - 16) + 7;

private static int redTypeOf(int id)
{
    switch (id) {
        case 1: case 9:  return 1;  // 車
        case 2: case 8:  return 2;  // 馬
        case 3: case 7:  return 3;  // 相
        case 4: case 6:  return 4;  // 仕
        case 5:          return 5;  // 帥
        case 10: case 11: return 6; // 炮
        default:         return 7;  // 12..16 兵
    }
}
```

黑方 `17..32` 与红方 `1..16` 同构（17↔1、18↔2……），减去 16 后走同一张表再 `+7`。

## 动作下标 0..4499

`index = (fromRow * 9 + fromCol) * 50 + offsetIndex`，即 **90 个起点 × 50 种位移**。

50 种位移按下面的顺序固定编号（`trainer/preprocess_xqdb.py` 里 `build_offsets()` 生成）：

| 下标 | 位移 (dr, dc) | 数量 | 覆盖棋子 |
|---|---|---|---|
| 0..7 | `(0, +1)..(0, +8)` 右 | 8 | 車 炮 將 兵 |
| 8..15 | `(0, -1)..(0, -8)` 左 | 8 | 車 炮 將 兵 |
| 16..24 | `(+1, 0)..(+9, 0)` 下 | 9 | 車 炮 將 兵 |
| 25..33 | `(-1, 0)..(-9, 0)` 上 | 9 | 車 炮 將 兵 |
| 34..41 | 馬的 8 个日字 | 8 | 馬 |
| 42..45 | 相的 4 个田字 | 4 | 相 象 |
| 46..49 | 仕的 4 个斜一格 | 4 | 仕 士 |

合计 **50**。注意：

- 將的一格直走、兵的前进与横移都落在 0..33 的直线集合里，不需要额外编码。
- 位移与棋子类型无关：車和炮共用同一组 34 个下标，这是刻意的，网络自己学。
- 起点无子、位移非法时 `encode_action` 返回 `-1`，这类样本不会写进文件。

## 分数语义

`score` 原值是 Pikafish 给出的 **走完该着之后** 的局面分、**行棋方视角**。

预处理时做两件事：

1. **换算成红方视角**：`value_red = score if side_to_move_is_red else -score`。
2. **对齐到局面本身**：`score_i` 描述的是"走完第 i 手之后"的局面，也就是第 `i+1` 个局面。
   所以每条样本用 **上一手** 的分数标注当前棋盘，零时间偏移。代价是每局少一个样本
   （`skip_step` 之后的第一个局面没有上一手参考分）。

已用子力独立验证：`+29993` 的样本是红方一兵临门绝杀、`-29995` 是黑方一卒绝杀，
符号与视角均正确。

单位是"分"，`+100` 表示红方多一个兵。将死值约为 `±(30000 - ply)`，已 clamp 到 `±32000`。

训练侧通常再归一化：`v = value_red / 3000.0` 后 clip 到 `[-1, 1]`，
或者 `tanh(value_red / 600.0)`。选哪种会影响价值头的 loss 量级，但都是单调变换。

## 抽样与过滤规则

- `skip_step` 之前的着法是随机的、分值为 0，**不产出样本**（但这些着法仍会推进棋盘，
  否则后续局面全错）。
- 全局按局随机保留，`keep_prob = max_positions / (总对局数 × 平均可用局面数)`，
  默认 `--max-positions 8000000`。
- `result = 2` 的对局（含随机招法、结果无参考价值）**照样采用**：我们用的是逐着分数，
  不用结果字段。
- 轻量校验（`check_move`）只查子力归属、目标占位、走法形状，不查蹩腿/塞象眼/将帅照面。
  校验失败的样本会被跳过并计入 `bad_moves`。
- 将帅缺失的局面不产出样本（随机前缀着法可能吃掉将帅，这种局面分无意义）。

## 清单文件

同名 `.json`：

```json
{
  "source_db": "...",
  "output": "...",
  "record_size": 95,
  "positions": 3000000,
  "games_used": 38211,
  "games_scanned": 38211,
  "keep_prob": 1.0,
  "seed": 20261205,
  "moves_checked": 3000000,
  "bad_moves": 0,
  "skipped_random_moves": 114633,
  "value_hist": {"win": 1200000, "draw": 600000, "loss": 1200000},
  "elapsed_seconds": 120.5,
  "action_space": 4500
}
```

## 读取示例（Python）

```python
import numpy as np

RECORD = np.dtype([("board", "u1", 90), ("action", "<u2"), ("value", "<i2"), ("side", "u1")])

data = np.fromfile("val.bin", dtype=RECORD)
print(len(data), data["board"][0].reshape(10, 9), int(data["action"][0]))
```

## 读取示例（Java）

```java
int RECORD = 95;
try (RandomAccessFile raf = new RandomAccessFile(path, "r")) {
    long count = raf.length() / RECORD;
    byte[] buf = new byte[RECORD];
    for (long i = 0; i < count; i++) {
        raf.seek(i * RECORD);
        raf.readFully(buf);
        int action = (buf[90] & 0xFF) | ((buf[91] & 0xFF) << 8);
        int value  = (short) ((buf[92] & 0xFF) | ((buf[93] & 0xFF) << 8));
        int side   = buf[94] & 0xFF;
        // buf[0..89] 是棋盘
    }
}
```

## 已知限制

- 每条样本只带一个 one-hot 动作，没有 top-k 策略分布。加载时先看损失面再决定是否加噪声。
- 没有存 `start_fen`、`skip_step`、`result`，这些只在预处理阶段有用。
- 文件没有魔数与版本号。**改动记录布局就必须改文件名**，否则旧文件会被静默误读。
