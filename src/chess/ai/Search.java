package chess.ai;

/**
 * Function: negamax + alpha-beta，带置换表、迭代加深、静止搜索。
 *
 * <p>分值约定：正数表示「行棋方占优」。将杀值 {@link #MATE} 减去层数，保证越快将死分越高。
 */
public final class Search
{
    public static final int MATE = 30000;
    public static final int INFINITE = 100000;

    private static final int TT_BITS = 20;
    private static final int TT_SIZE = 1 << TT_BITS;
    private static final int TT_MASK = TT_SIZE - 1;

    private static final byte FLAG_EXACT = 0;
    private static final byte FLAG_LOWER = 1;
    private static final byte FLAG_UPPER = 2;

    private static final int MAX_PLY = 96;

    private final Position position;
    private final Evaluator evaluator;

    private final long[] tableKeys = new long[TT_SIZE];
    private final int[] tableMoves = new int[TT_SIZE];
    private final short[] tableScores = new short[TT_SIZE];
    private final byte[] tableDepths = new byte[TT_SIZE];
    private final byte[] tableFlags = new byte[TT_SIZE];

    private final int[][] moveBuffers = new int[MAX_PLY + 2][MoveGen.MAX_MOVES];
    private final int[][] scoreBuffers = new int[MAX_PLY + 2][MoveGen.MAX_MOVES];

    /** 当前搜索路径上的局面哈希, 用于重复局面判和 */
    private final long[] pathHashes = new long[MAX_PLY + 2];

    /** 本局已经出现过的局面哈希（由调用方喂入）, 用于跨手判和 */
    private long[] repeatHashes = new long[0];

    private int gameRepeatCount = 0;

    private long nodes;
    private long deadline;
    private int bestMove;
    private int bestScore;
    private int completedDepth;

    private PolicyNetwork policyNetwork;
    private int rootCandidateLimit;
    private float[] rootLogits;

    /** 价值头混合比例（百分比）与每次搜索的估值预算，避免手写前向拖垮 NPS。 */
    private int valueBlend = 50;
    private int valueBudget = 16;
    private int valueLeft;

    private static final class TimeUp extends RuntimeException
    {
        TimeUp()
        {
            super(null, null, false, false);
        }
    }

    public Search(Position position, Evaluator evaluator)
    {
        this.position = position;
        this.evaluator = evaluator;
    }

    /**
     * Function: 用策略网给根节点着法排序，只展开前 candidateLimit 个。
     *
     * @param network        已加载的策略网，传 null 表示关闭
     * @param candidateLimit 根节点最多展开几个着法，<=0 表示不限
     */
    public Search withPolicy(PolicyNetwork network, int candidateLimit)
    {
        this.policyNetwork = network;
        this.rootCandidateLimit = candidateLimit;
        return this;
    }

    /** Function: 配置价值头混合；blend<=0 或 budget<=0 表示关闭，退回纯手写评估。 */
    public Search withValue(int blendPercent, int budget)
    {
        this.valueBlend = Math.max(0, Math.min(100, blendPercent));
        this.valueBudget = Math.max(0, budget);
        return this;
    }

    /** Function: 叶节点评估；预算内混入网络价值，超出预算用原评估器。 */
    private int evaluatedScore(int ply)
    {
        int hand = evaluator.evaluate(position);
        if (ply < 2 || valueBlend <= 0 || valueLeft <= 0
                || policyNetwork == null || !policyNetwork.hasValue())
        {
            return hand;
        }
        valueLeft--;
        int network = policyNetwork.evaluate(position);
        return (hand * (100 - valueBlend) + network * valueBlend) / 100;
    }

    /** Function: 迭代加深搜索，返回是否正常完成（false 表示超时中断）。 */
    /** Function: 喂入本局已出现过的局面哈希（不含当前局面）；搜索中命中即按和棋 0 分处理。 */
    public void setGameRepeatHashes(long[] hashes)
    {
        repeatHashes = hashes == null ? new long[0] : hashes;
        gameRepeatCount = repeatHashes.length;
    }

    public boolean search(int maxDepth, long timeLimitMillis)    {
        nodes = 0L;
        completedDepth = 0;
        bestMove = 0;
        bestScore = 0;
        valueLeft = valueBudget;
        rootLogits = policyNetwork == null ? null : policyNetwork.forward(position);
        deadline = timeLimitMillis > 0
                ? System.nanoTime() + timeLimitMillis * 1_000_000L
                : Long.MAX_VALUE;

        boolean finished = true;
        for (int depth = 1; depth <= maxDepth; depth++)
        {
            try
            {
                int score = negamax(depth, -INFINITE, INFINITE, 0);
                bestScore = score;
                int slot = (int) (position.hash() & TT_MASK);
                if (tableKeys[slot] == position.hash())
                {
                    bestMove = tableMoves[slot];
                }
                completedDepth = depth;
                if (Math.abs(score) > MATE - 200)
                {
                    break;
                }
            }
            catch (TimeUp ignored)
            {
                finished = false;
                break;
            }
        }
        return finished;
    }

    public int bestMove()
    {
        return bestMove;
    }

    public int bestScore()
    {
        return bestScore;
    }

    public int completedDepth()
    {
        return completedDepth;
    }

    public long nodeCount()
    {
        return nodes;
    }

    /**
     * Function: 从置换表回溯主变。
     *
     * <p>回溯期间会真的走子，因此用 try/finally 保证无论怎么退出都把棋盘原样还原。
     */
    public String principalVariation()
    {
        int[] moves = new int[64];
        int[] captures = new int[64];
        int length = 0;
        StringBuilder builder = new StringBuilder();
        try
        {
            while (length < moves.length)
            {
                int slot = (int) (position.hash() & TT_MASK);
                if (tableKeys[slot] != position.hash())
                {
                    break;
                }
                int move = tableMoves[slot];
                if (move == 0)
                {
                    break;
                }
                captures[length] = position.make(move);
                moves[length] = move;
                length++;
                builder.append(describe(move)).append(' ');
            }
        }
        finally
        {
            while (length > 0)
            {
                length--;
                position.unmake(moves[length], captures[length]);
            }
        }
        return builder.toString().trim();
    }

    public static String describe(int move)
    {
        int from = Position.fromOf(move);
        int to = Position.toOf(move);
        return String.format("(%d,%d)->(%d,%d)", from / 9, from % 9, to / 9, to % 9);
    }

    /**
     * Function: 判当前局面是否在搜索路径上出现过（同一步方，两回合前）。
     *
     * <p>为什么会走循环：同分走法在纯评估下等价，引擎会在两个局面间来回磨。
     * 把重复局面判为和（0 分），正分方就会主动避开、负分方才会求重复，循环自然消失。
     */
    private boolean isRepetition(int ply)
    {
        long hash = position.hash();
        for (int index = ply - 2; index >= 0; index -= 2)
        {
            if (pathHashes[index] == hash)
            {
                return true;
            }
        }
        if (ply > 0)
        {
            for (int index = 0; index < gameRepeatCount; index++)
            {
                if (repeatHashes[index] == hash)
                {
                    return true;
                }
            }
        }
        return false;
    }

    private int negamax(int depth, int alpha, int beta, int ply)
    {
        if ((++nodes & 1023L) == 0L && System.nanoTime() > deadline)
        {
            throw new TimeUp();
        }
        if (ply >= MAX_PLY)
        {
            return evaluatedScore(ply);
        }
        if (isRepetition(ply))
        {
            return 0;
        }
        pathHashes[ply] = position.hash();
        if (depth <= 0)
        {
            return quiescence(alpha, beta, ply);
        }

        int slot = (int) (position.hash() & TT_MASK);
        int tableMove = 0;
        if (tableKeys[slot] == position.hash())
        {
            tableMove = tableMoves[slot];
            if (tableDepths[slot] >= depth)
            {
                int stored = scoreFromTable(tableScores[slot], ply);
                byte flag = tableFlags[slot];
                if (flag == FLAG_EXACT)
                {
                    return stored;
                }
                if (flag == FLAG_LOWER && stored >= beta)
                {
                    return stored;
                }
                if (flag == FLAG_UPPER && stored <= alpha)
                {
                    return stored;
                }
            }
        }

        int[] moves = moveBuffers[ply];
        int[] scores = scoreBuffers[ply];
        int count = MoveGen.generateLegalMoves(position, moves);
        if (count == 0)
        {
            return -MATE + ply;
        }

        orderMoves(moves, scores, count, tableMove);
        if (ply == 0 && rootLogits != null)
        {
            for (int i = 0; i < count; i++)
            {
                int action = ActionSpace.indexOfMove(moves[i]);
                scores[i] = action < 0 ? Integer.MIN_VALUE : (int) (rootLogits[action] * 1000f);
            }
            sortByScores(moves, scores, count);
            if (rootCandidateLimit > 0 && count > rootCandidateLimit)
            {
                count = rootCandidateLimit;
            }
        }

        int originalAlpha = alpha;
        int best = -INFINITE;
        int bestLocal = moves[0];
        for (int i = 0; i < count; i++)
        {
            int move = moves[i];
            int captured = position.make(move);
            int score;
            try
            {
                score = -negamax(depth - 1, -beta, -alpha, ply + 1);
            }
            finally
            {
                position.unmake(move, captured);
            }

            if (score > best)
            {
                best = score;
                bestLocal = move;
            }
            if (score > alpha)
            {
                alpha = score;
            }
            if (alpha >= beta)
            {
                break;
            }
        }

        byte flag = best <= originalAlpha ? FLAG_UPPER
                : best >= beta ? FLAG_LOWER : FLAG_EXACT;
        tableKeys[slot] = position.hash();
        tableMoves[slot] = bestLocal;
        tableScores[slot] = (short) scoreToTable(best, ply);
        tableDepths[slot] = (byte) depth;
        tableFlags[slot] = flag;
        return best;
    }

    private int quiescence(int alpha, int beta, int ply)
    {
        if ((++nodes & 1023L) == 0L && System.nanoTime() > deadline)
        {
            throw new TimeUp();
        }
        if (ply >= MAX_PLY - 1)
        {
            return evaluatedScore(ply);
        }

        boolean inCheck = position.isChecked(position.side());
        if (!inCheck)
        {
            int standPat = evaluatedScore(ply);
            if (standPat >= beta)
            {
                return standPat;
            }
            if (standPat > alpha)
            {
                alpha = standPat;
            }
        }

        int[] moves = moveBuffers[ply];
        int[] scores = scoreBuffers[ply];
        int count = MoveGen.generateLegalMoves(position, moves);
        if (count == 0)
        {
            return inCheck ? -MATE + ply : alpha;
        }
        orderMoves(moves, scores, count, 0);

        int searched = 0;
        for (int i = 0; i < count; i++)
        {
            int move = moves[i];
            if (!inCheck && position.at(Position.toOf(move)) == Position.EMPTY)
            {
                continue;
            }
            int captured = position.make(move);
            int score;
            try
            {
                score = -quiescence(-beta, -alpha, ply + 1);
            }
            finally
            {
                position.unmake(move, captured);
            }
            searched++;

            if (score > alpha)
            {
                alpha = score;
            }
            if (alpha >= beta)
            {
                break;
            }
        }
        if (inCheck && searched == 0)
        {
            return -MATE + ply;
        }
        return alpha;
    }

    /** Function: 置换表优先，其次 MVV-LVA。 */
    private void orderMoves(int[] moves, int[] scores, int count, int tableMove)
    {
        for (int i = 0; i < count; i++)
        {
            int move = moves[i];
            if (move == tableMove)
            {
                scores[i] = 1 << 30;
                continue;
            }
            int victim = position.at(Position.toOf(move));
            if (victim == Position.EMPTY)
            {
                scores[i] = 0;
                continue;
            }
            int attacker = position.at(Position.fromOf(move));
            scores[i] = 1_000_000 + VALUE_OF[Position.typeOf(victim)] * 16
                    - VALUE_OF[Position.typeOf(attacker)];
        }

        sortByScores(moves, scores, count);
    }

    /** Function: 按 scores 从大到小重排（插入排序，着法数少，比装箱排序快）。 */
    private static void sortByScores(int[] moves, int[] scores, int count)
    {
        for (int i = 1; i < count; i++)
        {
            int move = moves[i];
            int score = scores[i];
            int j = i - 1;
            while (j >= 0 && scores[j] < score)
            {
                moves[j + 1] = moves[j];
                scores[j + 1] = scores[j];
                j--;
            }
            moves[j + 1] = move;
            scores[j + 1] = score;
        }
    }

    private static int scoreToTable(int score, int ply)
    {
        if (score > MATE - 200)
        {
            return score + ply;
        }
        if (score < -MATE + 200)
        {
            return score - ply;
        }
        return score;
    }

    private static int scoreFromTable(int stored, int ply)
    {
        if (stored > MATE - 200)
        {
            return stored - ply;
        }
        if (stored < -MATE + 200)
        {
            return stored + ply;
        }
        return stored;
    }

    private static final int[] VALUE_OF = {0, 900, 400, 200, 200, 0, 450, 100};
}
