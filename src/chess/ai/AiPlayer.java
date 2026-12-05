package chess.ai;

/**
 * Function: 一步棋的决策入口。纯计算，不碰 Swing，调用方自己决定放哪个线程。
 *
 * <p>约定：传入的是棋盘快照与行棋方，返回 {fromRow, fromCol, toRow, toCol}，无着可走返回 null。
 */
public final class AiPlayer
{
    private final PolicyNetwork policyNetwork;
    private final int rootCandidates;
    private final int maxDepth;
    private final long timeLimitMillis;

    public AiPlayer(PolicyNetwork policyNetwork, int rootCandidates, int maxDepth, long timeLimitMillis)
    {
        this.policyNetwork = policyNetwork;
        this.rootCandidates = rootCandidates;
        this.maxDepth = maxDepth;
        this.timeLimitMillis = timeLimitMillis;
    }

    /** Function: 算出一步棋；无合法着法时返回 null。 */
    public int[] choose(int[][] board, boolean redTurn)
    {
        Position position = BoardBridge.toEngine(board, redTurn);
        Search search = new Search(position, new MaterialEvaluator());
        if (policyNetwork != null)
        {
            search.withPolicy(policyNetwork, rootCandidates);
        }
        search.search(maxDepth, timeLimitMillis);
        int move = search.bestMove();
        if (move == 0)
        {
            return null;
        }
        return BoardBridge.toGrid(move);
    }

    /** Function: 同 {@link #choose}，但带诊断信息，供对局记录使用。 */
    public int[] chooseWithInfo(int[][] board, boolean redTurn, long[] diagnostics)
    {
        Position position = BoardBridge.toEngine(board, redTurn);
        Search search = new Search(position, new MaterialEvaluator());
        if (policyNetwork != null)
        {
            search.withPolicy(policyNetwork, rootCandidates);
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
