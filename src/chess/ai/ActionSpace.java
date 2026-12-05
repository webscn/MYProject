package chess.ai;

/**
 * Function: 走法到策略网输出下标的映射。4500 = 90 个起点 × 50 个位移。
 *
 * <p>位移表顺序必须与 {@code trainer/preprocess_xqdb.py} 的 {@code build_offsets()} 逐项一致，
 * 否则训练出来的 logits 会错位——这类错误不会报错，只会让网"看起来很笨"。
 */
public final class ActionSpace
{
    public static final int ACTION_SPACE = 4500;
    public static final int OFFSET_COUNT = 50;

    private static final int[] OFFSET_ROWS = new int[OFFSET_COUNT];
    private static final int[] OFFSET_COLS = new int[OFFSET_COUNT];

    private static final int DELTA_BASE = 9;
    private static final int DELTA_WIDTH = 18;
    private static final int[] INDEX_OF_DELTA = new int[(10 + 9) * DELTA_WIDTH + 1];

    static
    {
        int index = 0;
        for (int dc = 1; dc <= 8; dc++)
        {
            put(index++, 0, dc);
        }
        for (int dc = 1; dc <= 8; dc++)
        {
            put(index++, 0, -dc);
        }
        for (int dr = 1; dr <= 9; dr++)
        {
            put(index++, dr, 0);
        }
        for (int dr = 1; dr <= 9; dr++)
        {
            put(index++, -dr, 0);
        }
        int[][] horse = {{1, 2}, {2, 1}, {-1, 2}, {-2, 1}, {1, -2}, {2, -1}, {-1, -2}, {-2, -1}};
        for (int[] delta : horse)
        {
            put(index++, delta[0], delta[1]);
        }
        int[][] elephant = {{2, 2}, {2, -2}, {-2, 2}, {-2, -2}};
        for (int[] delta : elephant)
        {
            put(index++, delta[0], delta[1]);
        }
        int[][] advisor = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (int[] delta : advisor)
        {
            put(index++, delta[0], delta[1]);
        }
        if (index != OFFSET_COUNT)
        {
            throw new IllegalStateException("位移表长度 " + index + " != " + OFFSET_COUNT);
        }
    }

    private ActionSpace()
    {
    }

    private static void put(int index, int dr, int dc)
    {
        OFFSET_ROWS[index] = dr;
        OFFSET_COLS[index] = dc;
        INDEX_OF_DELTA[(dr + DELTA_BASE) * DELTA_WIDTH + (dc + DELTA_BASE)] = index + 1;
    }

    /** Function: 由起点与位移下标算出目标格；越界返回 -1。 */
    public static int targetOf(int fromSquare, int offsetIndex)
    {
        int row = fromSquare / 9 + OFFSET_ROWS[offsetIndex];
        int col = fromSquare % 9 + OFFSET_COLS[offsetIndex];
        if (row < 0 || row >= 10 || col < 0 || col >= 9)
        {
            return -1;
        }
        return row * 9 + col;
    }

    /** Function: 由起点、目标格算出位移下标；不构成合法位移返回 -1。 */
    public static int offsetIndexOf(int fromSquare, int toSquare)
    {
        int dr = toSquare / 9 - fromSquare / 9;
        int dc = toSquare % 9 - fromSquare % 9;
        int row = dr + DELTA_BASE;
        int col = dc + DELTA_BASE;
        if (row < 0 || row >= 19 || col < 0 || col >= DELTA_WIDTH)
        {
            return -1;
        }
        return INDEX_OF_DELTA[row * DELTA_WIDTH + col] - 1;
    }

    /** Function: 由 from*90+to 形式的走法算出 0..4499 的下标；非法返回 -1。 */
    public static int indexOfMove(int move)
    {
        int from = move / 90;
        int to = move % 90;
        int offsetIndex = offsetIndexOf(from, to);
        return offsetIndex < 0 ? -1 : from * OFFSET_COUNT + offsetIndex;
    }

    public static int actionSpace()
    {
        return ACTION_SPACE;
    }
}
