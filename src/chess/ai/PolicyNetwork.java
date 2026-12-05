package chess.ai;

import java.io.DataInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Function: 策略网前向推理。手写卷积，只依赖 float[]，不引第三方库。
 *
 * <p>结构必须与 {@code trainer/train_policy.py} 完全一致：
 * <pre>
 *   stem  conv3x3 15->C, relu
 *   4 x   [conv3x3 C->C, relu, conv3x3 C->C, add, relu]
 *   head  conv1x1 C->16, relu, flatten(1440), linear -> 4500 logits
 * </pre>
 * 权重文件里的 BN 已在导出时折进卷积，所以这里没有 BN。
 */
public final class PolicyNetwork
{
    private static final byte[] MAGIC = {'X', 'Q', 'N', 'W'};
    private static final int VERSION = 1;
    private static final int ACTION_SPACE = 4500;
    private static final int HEAD_CHANNELS = 16;
    private static final int PLANES = 15;

    private final int channels;
    private final int blocks;

    private final float[] stemWeights;
    private final float[] stemBias;

    private final float[][] blockWeightA;
    private final float[][] blockBiasA;
    private final float[][] blockWeightB;
    private final float[][] blockBiasB;

    private final float[] headWeights;
    private final float[] headBias;
    private final float[] linearWeights;
    private final float[] linearBias;

    // 复用的中间缓冲，避免每次推理都分配
    private final float[] input = new float[PLANES * 90];
    private final float[] stemOut;
    private final float[] scratchA;
    private float[] scratchB;
    private final float[] headOut = new float[HEAD_CHANNELS * 90];

    private PolicyNetwork(int channels, int blocks,
                          float[] stemWeights, float[] stemBias,
                          float[][] blockWeightA, float[][] blockBiasA,
                          float[][] blockWeightB, float[][] blockBiasB,
                          float[] headWeights, float[] headBias,
                          float[] linearWeights, float[] linearBias)
    {
        this.channels = channels;
        this.blocks = blocks;
        this.stemWeights = stemWeights;
        this.stemBias = stemBias;
        this.blockWeightA = blockWeightA;
        this.blockBiasA = blockBiasA;
        this.blockWeightB = blockWeightB;
        this.blockBiasB = blockBiasB;
        this.headWeights = headWeights;
        this.headBias = headBias;
        this.linearWeights = linearWeights;
        this.linearBias = linearBias;
        this.stemOut = new float[channels * 90];
        this.scratchA = new float[channels * 90];
        this.scratchB = new float[channels * 90];
    }

    public static PolicyNetwork load(String path) throws IOException
    {
        try (InputStream raw = new FileInputStream(path);
             DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(raw, 1 << 16)))
        {
            byte[] magic = new byte[4];
            in.readFully(magic);
            for (int i = 0; i < 4; i++)
            {
                if (magic[i] != MAGIC[i])
                {
                    throw new IOException("权重文件魔数不对: " + new String(magic));
                }
            }
            int version = readIntLittleEndian(in);
            if (version != VERSION)
            {
                throw new IOException("权重文件版本不支持: " + version);
            }
            int tensorCount = readIntLittleEndian(in);
            if (tensorCount < 6)
            {
                throw new IOException("权重文件张量数过少: " + tensorCount);
            }

            Tensor stem = readTensor(in);
            requireShape(stem, "stem", new int[]{-1, 15, 3, 3});
            int channels = stem.dims[0];
            // 张量构成：stem 1 个 + 每个残差块 2 个 + 策略头 conv 1 个 + 全连接 1 个
            int blocks = (tensorCount - 3) / 2;
            if (blocks < 1 || blocks * 2 + 3 != tensorCount)
            {
                throw new IOException("权重文件张量数无法解析: " + tensorCount);
            }

            float[][] weightA = new float[blocks][];
            float[][] biasA = new float[blocks][];
            float[][] weightB = new float[blocks][];
            float[][] biasB = new float[blocks][];
            for (int i = 0; i < blocks; i++)
            {
                Tensor a = readTensor(in);
                requireShape(a, "block" + i + ".conv1", new int[]{channels, channels, 3, 3});
                weightA[i] = a.data;
                biasA[i] = a.bias;
                Tensor b = readTensor(in);
                requireShape(b, "block" + i + ".conv2", new int[]{channels, channels, 3, 3});
                weightB[i] = b.data;
                biasB[i] = b.bias;
            }

            Tensor head = readTensor(in);
            requireShape(head, "head.conv", new int[]{HEAD_CHANNELS, channels, 1, 1});
            Tensor linear = readTensor(in);
            requireShape(linear, "head.linear", new int[]{ACTION_SPACE, HEAD_CHANNELS * 90});

            return new PolicyNetwork(channels, blocks, stem.data, stem.bias,
                    weightA, biasA, weightB, biasB, head.data, head.bias, linear.data, linear.bias);
        }
    }

    public int channels()
    {
        return channels;
    }

    public int blocks()
    {
        return blocks;
    }

    /** Function: 前向推理，返回 4500 维策略 logits。 */
    public float[] forward(Position position)
    {
        encode(position);
        convolve(input, stemOut, stemWeights, stemBias, PLANES, channels, 1, true);

        float[] current = stemOut;
        for (int block = 0; block < blocks; block++)
        {
            convolve(current, scratchA, blockWeightA[block], blockBiasA[block], channels, channels, 1, true);
            convolve(scratchA, scratchB, blockWeightB[block], blockBiasB[block], channels, channels, 1, false);
            for (int i = 0; i < scratchB.length; i++)
            {
                scratchB[i] = Math.max(0f, scratchB[i] + current[i]);
            }
            float[] swap = current;
            current = scratchB;
            scratchB = swap;
        }

        convolve(current, headOut, headWeights, headBias, channels, HEAD_CHANNELS, 0, true);
        return linear();
    }

    /** Function: 把棋盘编码成 15 张 10x9 平面，顺序与训练脚本一致。 */
    private void encode(Position position)
    {
        java.util.Arrays.fill(input, 0f);
        int sidePlaneBase = 14 * 90;
        for (int square = 0; square < 90; square++)
        {
            int piece = position.at(square);
            if (piece == Position.EMPTY)
            {
                continue;
            }
            int type = Position.typeOf(piece);
            int plane = Position.colorOf(piece) == Position.RED ? type - 1 : type + 6;
            input[plane * 90 + square] = 1f;
        }
        if (position.side() == Position.RED)
        {
            for (int i = 0; i < 90; i++)
            {
                input[sidePlaneBase + i] = 1f;
            }
        }
    }

    /** Function: 通用卷积（padding 固定 1，kernel 固定 3 或 1）。 */
    private void convolve(float[] source, float[] target, float[] weights, float[] bias,
                          int inChannels, int outChannels, int pad, boolean relu)
    {
        int kernel = pad == 1 ? 3 : 1;
        java.util.Arrays.fill(target, 0f);
        int kernelSize = kernel * kernel;
        for (int outChannel = 0; outChannel < outChannels; outChannel++)
        {
            int outBase = outChannel * 90;
            float biasValue = bias[outChannel];
            for (int row = 0; row < 10; row++)
            {
                for (int col = 0; col < 9; col++)
                {
                    float sum = biasValue;
                    for (int inChannel = 0; inChannel < inChannels; inChannel++)
                    {
                        int weightBase = (outChannel * inChannels + inChannel) * kernelSize;
                        int inBase = inChannel * 90;
                        for (int kernelRow = 0; kernelRow < kernel; kernelRow++)
                        {
                            int sourceRow = row + kernelRow - pad;
                            if (sourceRow < 0 || sourceRow >= 10)
                            {
                                continue;
                            }
                            for (int kernelCol = 0; kernelCol < kernel; kernelCol++)
                            {
                                int sourceCol = col + kernelCol - pad;
                                if (sourceCol < 0 || sourceCol >= 9)
                                {
                                    continue;
                                }
                                sum += source[inBase + sourceRow * 9 + sourceCol]
                                        * weights[weightBase + kernelRow * kernel + kernelCol];
                            }
                        }
                    }
                    target[outBase + row * 9 + col] = relu ? Math.max(0f, sum) : sum;
                }
            }
        }
    }

    private float[] linear()
    {
        float[] logits = new float[ACTION_SPACE];
        for (int out = 0; out < ACTION_SPACE; out++)
        {
            int base = out * headOut.length;
            float sum = linearBias[out];
            for (int i = 0; i < headOut.length; i++)
            {
                sum += linearWeights[base + i] * headOut[i];
            }
            logits[out] = sum;
        }
        return logits;
    }

    private static final class Tensor
    {
        final int[] dims;
        final float[] data;
        final float[] bias;

        Tensor(int[] dims, float[] data, float[] bias)
        {
            this.dims = dims;
            this.data = data;
            this.bias = bias;
        }
    }

    private static Tensor readTensor(DataInputStream in) throws IOException
    {
        int ndim = readIntLittleEndian(in);
        if (ndim < 1 || ndim > 4)
        {
            throw new IOException("张量维度非法: " + ndim);
        }
        int[] dims = new int[ndim];
        int total = 1;
        for (int i = 0; i < ndim; i++)
        {
            dims[i] = readIntLittleEndian(in);
            if (dims[i] <= 0)
            {
                throw new IOException("张量形状非法: " + java.util.Arrays.toString(dims));
            }
            total *= dims[i];
        }
        float[] data = new float[total];
        for (int i = 0; i < total; i++)
        {
            data[i] = readFloatLittleEndian(in);
        }
        float[] bias = new float[dims[0]];
        for (int i = 0; i < bias.length; i++)
        {
            bias[i] = readFloatLittleEndian(in);
        }
        return new Tensor(dims, data, bias);
    }

    /** Function: DataInputStream 是大端，权重文件由 Python struct "<" 写成小端，这里逐字翻转。 */
    private static int readIntLittleEndian(DataInputStream in) throws IOException
    {
        return Integer.reverseBytes(in.readInt());
    }

    private static float readFloatLittleEndian(DataInputStream in) throws IOException
    {
        return Float.intBitsToFloat(Integer.reverseBytes(in.readInt()));
    }

    private static void requireShape(Tensor tensor, String name, int[] expected) throws IOException    {
        if (tensor.dims.length != expected.length)
        {
            throw new IOException(name + " 维度数不符: " + java.util.Arrays.toString(tensor.dims));
        }
        for (int i = 0; i < expected.length; i++)
        {
            if (expected[i] >= 0 && expected[i] != tensor.dims[i])
            {
                throw new IOException(name + " 形状不符: " + java.util.Arrays.toString(tensor.dims)
                        + " 期望 " + java.util.Arrays.toString(expected));
            }
        }
    }
}
