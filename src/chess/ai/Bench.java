package chess.ai;

import java.util.Locale;

/**
 * Function: 搜索基准。用固定局面集跑固定深度，打印分值、主变、节点数与每秒节点数。
 *
 * <p>用途是盯住"同深度的节点数是否失控"和"NPS 是否掉档"，而不是看分值好不好看。
 */
public final class Bench
{
    private static final String START_FEN = "rnbakabnr/9/1c5c1/p1p1p1p1p/9/9/P1P1P1P1P/1C5C1/9/RNBAKABNR w - - 0 1";

    /** 一步弃马的中局局面，考察搜索能否找到强制手段。 */
    private static final String MIDGAME_FEN = "r1bakab1r/9/1cn3n2/p1p1p1p1p/9/9/P1P1P1P1P/1CN3N2/9/R1BAKAB1R w - - 0 1";

    /** 残局：红方双车对黑方车仕相全。 */
    private static final String ENDGAME_FEN = "3k5/9/9/9/9/9/9/2R6/4R4/4K4 w - - 0 1";

    private static final String[] NAMES = {"start", "midgame", "endgame"};
    private static final String[] FENS = {START_FEN, MIDGAME_FEN, ENDGAME_FEN};

    private Bench()
    {
    }

    public static void main(String[] args) throws Exception
    {
        int maxDepth = args.length > 0 ? Integer.parseInt(args[0]) : 6;
        long timeLimit = args.length > 1 ? Long.parseLong(args[1]) : 5000L;
        PolicyNetwork network = args.length > 2 ? PolicyNetwork.load(args[2]) : null;
        int rootCandidates = args.length > 3 ? Integer.parseInt(args[3]) : 12;

        Position position = new Position();
        Evaluator evaluator = new MaterialEvaluator();

        System.out.printf(Locale.ROOT, "策略网: %s  根候选: %d%n",
                network == null ? "关闭" : "已加载", network == null ? 0 : rootCandidates);
        System.out.printf(Locale.ROOT, "%-8s %6s %10s %12s %12s %10s  %s%n",
                "position", "depth", "score", "nodes", "nps", "ms", "pv");
        for (int i = 0; i < FENS.length; i++)
        {
            position.setFromFen(FENS[i]);
            Search search = new Search(position, evaluator);
            if (network != null)
            {
                search.withPolicy(network, rootCandidates);
            }
            long started = System.nanoTime();
            boolean finished = search.search(maxDepth, timeLimit);
            long elapsed = (System.nanoTime() - started) / 1_000_000L;
            long nodes = search.nodeCount();
            long nps = elapsed > 0 ? nodes * 1000L / elapsed : 0L;
            System.out.printf(Locale.ROOT, "%-8s %6d %10d %12d %12d %10d  %s%s%n",
                    NAMES[i], search.completedDepth(), search.bestScore(), nodes, nps, elapsed,
                    search.principalVariation(), finished ? "" : " (timeout)");
        }
    }
}
