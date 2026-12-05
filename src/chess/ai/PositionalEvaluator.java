package chess.ai;

/**
 * Function: 带位置项的评估 —— 子力 + 兵过河/靠中 + 馬炮居中 + 車控线 + 仕相完整度 + 将帅护子。
 *
 * <p>约定与 {@link MaterialEvaluator} 相同：返回值是行棋方视角，正数表示行棋方占优。
 * <p>为什么需要它：纯子力评估在子力相等时所有走法同分，AI 会来回磨子（自对弈里表现为
 * 二十手内反复动同一只车）。位置项给出"哪个同分走法更有前途"的排序依据。
 */
public final class PositionalEvaluator implements Evaluator
{
    private static final int CHARIOT = 1;

    private static final int HORSE = 2;

    private static final int ELEPHANT = 3;

    private static final int ADVISOR = 4;

    private static final int GENERAL = 5;

    private static final int CANNON = 6;

    private static final int SOLDIER = 7;

    /** 子力基础分，下标即棋子类型 */
    private static final int[] VALUE = {0, 900, 400, 200, 200, 0, 450, 100};

    /** 红兵按行给分：行 6 是起点，行 0 是对方底线 */
    private static final int[] SOLDIER_ROW_BONUS = {120, 100, 80, 60, 35, 15, 0};

    /** 列 c 的中路加成，越靠中路越好 */
    private static final int[] CENTER_BONUS = {-12, -6, 4, 10, 14, 10, 4, -6, -12};

    public PositionalEvaluator()
    {
    }

    @Override
    public int evaluate(Position position)
    {
        int redScore = evaluateRed(position);
        return position.side() == Position.RED ? redScore : -redScore;
    }

    private static int evaluateRed(Position position)
    {
        int score = 0;
        int[] count = new int[8];
        int redSoldierOnFile = 0;
        int blackSoldierOnFile = 0;
        for (int square = 0; square < 90; square++)
        {
            int piece = position.at(square);
            if (piece == Position.EMPTY)
            {
                continue;
            }
            int type = Position.typeOf(piece);
            boolean red = piece <= 7;
            count[type] += red ? 1 : -1;
            int row = square / 9;
            int col = square % 9;
            int myRow = red ? row : 9 - row;
            int myCol = col;
            if (type == SOLDIER)
            {
                int bonus = SOLDIER_ROW_BONUS[Math.min(myRow, 6)] + CENTER_BONUS[myCol];
                score += red ? bonus : -bonus;
                if (red)
                {
                    if (row <= 4)
                    {
                        redSoldierOnFile |= 1 << col;
                    }
                }
                else if (row >= 5)
                {
                    blackSoldierOnFile |= 1 << col;
                }
                continue;
            }
            int positional = 0;
            if (type == HORSE || type == CANNON)
            {
                positional += CENTER_BONUS[myCol] + (myRow <= 4 ? 6 : 0);
            }
            else if (type == ELEPHANT || type == ADVISOR)
            {
                positional += 4;
            }
            else if (type == GENERAL)
            {
                positional += 0;
            }
            score += red ? positional : -positional;
        }

        for (int type = 1; type < 8; type++)
        {
            if (type == GENERAL)
            {
                continue;
            }
            score += count[type] * VALUE[type];
        }

        score += fileOpenness(position, redSoldierOnFile, blackSoldierOnFile);
        score += kingGuard(position, true) - kingGuard(position, false);
        return score;
    }

    /** Function: 車在无己方兵遮挡的纵线上加分，鼓励沿空线施压 */
    private static int fileOpenness(Position position, int redSoldierOnFile, int blackSoldierOnFile)
    {
        int bonus = 0;
        for (int square = 0; square < 90; square++)
        {
            int piece = position.at(square);
            if (piece == Position.EMPTY || Position.typeOf(piece) != CHARIOT)
            {
                continue;
            }
            int col = square % 9;
            boolean red = piece <= 7;
            boolean blocked = red ? (redSoldierOnFile & (1 << col)) != 0 : (blackSoldierOnFile & (1 << col)) != 0;
            if (!blocked)
            {
                bonus += red ? 18 : -18;
            }
        }
        return bonus;
    }

    /** Function: 九宫周围 3x3 内己方子数，缺仕相时扣分（将帅裸露） */
    private static int kingGuard(Position position, boolean red)
    {
        int general = position.generalSquare(red ? Position.RED : Position.BLACK);
        if (general < 0)
        {
            return red ? -4000 : 4000;
        }
        int generalRow = general / 9;
        int generalCol = general % 9;
        int guards = 0;
        for (int row = Math.max(0, generalRow - 1); row <= Math.min(9, generalRow + 1); row++)
        {
            for (int col = Math.max(0, generalCol - 1); col <= Math.min(8, generalCol + 1); col++)
            {
                int piece = position.at(row * 9 + col);
                if (piece == Position.EMPTY || (piece <= 7) != red || Position.typeOf(piece) == GENERAL)
                {
                    continue;
                }
                guards++;
            }
        }
        int score = guards * 12;
        int advisors = 0;
        int elephants = 0;
        for (int square = 0; square < 90; square++)
        {
            int piece = position.at(square);
            if (piece == Position.EMPTY || (piece <= 7) != red)
            {
                continue;
            }
            int type = Position.typeOf(piece);
            if (type == ADVISOR)
            {
                advisors++;
            }
            else if (type == ELEPHANT)
            {
                elephants++;
            }
        }
        score += advisors * 10 + elephants * 8;
        if (advisors < 1 && elephants < 1)
        {
            score -= 40;
        }
        return score;
    }
}
