package chess.ai;

/**
 * Function: 子力评估。车炮马为核心，兵过河加分。
 *
 * <p>刻意做得简陋：它的作用是让搜索层先能下棋、能跑通对局，而不是提供棋力。
 * 真正的位置评估交给神经网络或后续的手写特征。
 */
public final class MaterialEvaluator implements Evaluator
{
    /** 下标是棋子类型 1..7。帥的分数只在被吃时有用，这里给 0。 */
    private static final int[] VALUE = {0, 900, 400, 200, 200, 0, 450, 100};

    /** 兵卒过河后的额外价值。 */
    private static final int CROSSED_SOLDIER_BONUS = 100;

    @Override
    public int evaluate(Position position)
    {
        int score = 0;
        for (int square = 0; square < Position.CELLS; square++)
        {
            int piece = position.at(square);
            if (piece == Position.EMPTY)
            {
                continue;
            }
            int type = Position.typeOf(piece);
            int value = VALUE[type];
            if (type == Position.SOLDIER)
            {
                int row = square / Position.COLS;
                boolean crossed = Position.colorOf(piece) == Position.RED ? row <= 4 : row >= 5;
                if (crossed)
                {
                    value += CROSSED_SOLDIER_BONUS;
                }
            }
            score += Position.colorOf(piece) == Position.RED ? value : -value;
        }
        return position.side() == Position.RED ? score : -score;
    }
}
