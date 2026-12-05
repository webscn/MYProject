package chess.ai;

/**
 * Function: 一步棋的决策入口。纯计算，不碰 Swing，调用方自己决定放哪个线程。
 *
 * <p>约定：传入的是棋盘快照与行棋方，返回 {fromRow, fromCol, toRow, toCol}，无着可走返回 null。
 */
public final class AiPlayer
{
    private final Evaluator evaluator;
    private final PolicyNetwork policyNetwork;
    private final int rootCandidates;
    private final int maxDepth;
    private final long timeLimitMillis;
    private final int valueBlend;
    private final int valueBudget;

    public AiPlayer(Evaluator evaluator, PolicyNetwork policyNetwork, int rootCandidates, int maxDepth, long timeLimitMillis)
    {
        this(evaluator, policyNetwork, rootCandidates, maxDepth, timeLimitMillis, 50, 16);
    }

    /** Function: 可配置价值头混合比例（百分比）与每次决策的估值次数预算。 */
    public AiPlayer(Evaluator evaluator, PolicyNetwork policyNetwork, int rootCandidates, int maxDepth,
                    long timeLimitMillis, int valueBlend, int valueBudget)
    {
        this.evaluator = evaluator;
        this.policyNetwork = policyNetwork;
        this.rootCandidates = rootCandidates;
        this.maxDepth = maxDepth;
        this.timeLimitMillis = timeLimitMillis;
        this.valueBlend = valueBlend;
        this.valueBudget = valueBudget;
    }

    /** Function: 用默认子力评估的快捷构造。 */
    public AiPlayer(PolicyNetwork policyNetwork, int rootCandidates, int maxDepth, long timeLimitMillis)
    {
        this(new MaterialEvaluator(), policyNetwork, rootCandidates, maxDepth, timeLimitMillis);
    }

    /** Function: 算出一步棋；无合法着法时返回 null。 */
    public int[] choose(int[][] board, boolean redTurn)
    {
        return choose(board, redTurn, null);
    }

    /**
     * Function: 同上, 但带着本局已出现过的棋盘序列, 让搜索避开重复局面。
     *
     * <p>为什么需要：纯评估下同分走法等价, 引擎会在两个局面间来回磨；把「已经出现过的局面」
     * 判为和（0 分）后, 想赢的一方会主动换招。{@code previousBoards} 可为 null 或空。
     */
    public int[] choose(int[][] board, boolean redTurn, java.util.List<PastPosition> previous)
    {
        Position position = BoardBridge.toEngine(board, redTurn);
        Search search = new Search(position, evaluator);
        if (previous != null && !previous.isEmpty())
        {
            search.setGameRepeatHashes(hashesOf(previous));
        }
        if (policyNetwork != null)
        {
            search.withPolicy(policyNetwork, rootCandidates).withValue(valueBlend, valueBudget);
        }
        search.search(maxDepth, timeLimitMillis);
        int move = search.bestMove();
        if (move == 0)
        {
            return null;
        }
        return BoardBridge.toGrid(move);
    }

    /** Function: 本局已经走过的局面（棋盘 + 该局面的行棋方） */
    public record PastPosition(int[][] board, boolean redTurn)
    {
    }

    private static long[] hashesOf(java.util.List<PastPosition> previous)
    {
        long[] hashes = new long[previous.size()];
        for (int index = 0; index < hashes.length; index++)
        {
            PastPosition past = previous.get(index);
            hashes[index] = BoardBridge.toEngine(past.board(), past.redTurn()).hash();
        }
        return hashes;
    }

    /** Function: 同 {@link #choose}，但带诊断信息，供对局记录使用。 */
    public int[] chooseWithInfo(int[][] board, boolean redTurn, long[] diagnostics)
    {
        Position position = BoardBridge.toEngine(board, redTurn);
        Search search = new Search(position, evaluator);
        if (policyNetwork != null)
        {
            search.withPolicy(policyNetwork, rootCandidates).withValue(valueBlend, valueBudget);
        }
        long started = System.nanoTime();
        search.search(maxDepth, timeLimitMillis);
        long elapsed = (System.nanoTime() - started) / 1_000_000L;
        if (diagnostics != null && diagnostics.length >= 4)
        {
            diagnostics[0] = search.completedDepth();
            diagnostics[1] = search.bestScore();
            diagnostics[2] = search.nodeCount();
            diagnostics[3] = elapsed;
        }
        int move = search.bestMove();
        return move == 0 ? null : BoardBridge.toGrid(move);
    }
}
