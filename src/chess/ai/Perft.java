package chess.ai;

/**
 * Function: perft 走子计数，用于验证着法生成的正确性。
 *
 * <p>标准开局（{@link Position#START_FEN}）的参考值：
 * <pre>
 *   D1 =       44
 *   D2 =    1,920
 *   D3 =   79,666
 *   D4 = 3,290,240
 * </pre>
 * 任一深度对不上，说明生成或撤销逻辑有错，搜索层不做任何事之前必须先对齐。
 *
 * <p>运行：{@code java -cp out chess.ai.Perft [深度] [FEN]}
 */
public final class Perft
{
    private static final long[] EXPECTED = {1L, 44L, 1_920L, 79_666L, 3_290_240L};

    private Perft()
    {
    }

    /** Function: 统计指定深度的合法着法序列总数。 */
    public static long count(Position pos, int depth)
    {
        int[][] buffers = new int[depth + 2][MoveGen.MAX_MOVES];
        return walk(pos, depth, buffers);
    }

    private static long walk(Position pos, int depth, int[][] buffers)
    {
        int[] buffer = buffers[depth];
        int count = MoveGen.generateLegalMoves(pos, buffer);
        if (depth <= 1)
        {
            return count;
        }
        long total = 0;
        for (int i = 0; i < count; i++)
        {
            int move = buffer[i];
            int captured = pos.make(move);
            total += walk(pos, depth - 1, buffers);
            pos.unmake(move, captured);
        }
        return total;
    }

    /** Function: 按根着法分列计数，用于定位分歧。 */
    public static void divide(Position pos, int depth)
    {
        int[] buffer = new int[MoveGen.MAX_MOVES];
        int count = MoveGen.generateLegalMoves(pos, buffer);
        long total = 0;
        for (int i = 0; i < count; i++)
        {
            int move = buffer[i];
            int captured = pos.make(move);
            long sub = depth <= 1 ? 1 : count(pos, depth - 1);
            pos.unmake(move, captured);
            total += sub;
            System.out.printf("  %s  %d%n", describe(move), sub);
        }
        System.out.println("根着法合计: " + total + "（" + count + " 个根着法）");
    }

    private static String describe(int move)
    {
        int from = Position.fromOf(move);
        int to = Position.toOf(move);
        return String.format("(%d,%d)->(%d,%d)", from / 9, from % 9, to / 9, to % 9);
    }

    public static void main(String[] args)
    {
        int depth = args.length > 0 ? Integer.parseInt(args[0]) : 4;
        String fen = args.length > 1 ? args[1] : Position.START_FEN;

        Position position = new Position();
        position.setFromFen(fen);
        System.out.println(position);
        System.out.println("深度  节点数        参考值        耗时");
        System.out.println("----  ------------  ------------  --------");

        boolean allMatch = true;
        for (int d = 1; d <= depth; d++)
        {
            long started = System.nanoTime();
            long nodes = count(position, d);
            double seconds = (System.nanoTime() - started) / 1e9;
            String expected = d < EXPECTED.length ? String.valueOf(EXPECTED[d]) : "-";
            boolean match = d >= EXPECTED.length || nodes == EXPECTED[d];
            allMatch &= match;
            System.out.printf("%4d  %,12d  %-12s  %6.2fs  %s%n",
                    d, nodes, expected, seconds,
                    d < EXPECTED.length ? (match ? "OK" : "不符") : "");
        }

        if (!allMatch)
        {
            System.out.println();
            System.out.println("存在不符，先跑 divide 定位：");
            divide(position, 1);
            System.exit(1);
        }
        System.out.println();
        System.out.println("全部通过。");
    }
}
