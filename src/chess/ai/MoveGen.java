package chess.ai;

/**
 * Function: 着法生成。
 *
 * <p>{@link #generatePseudoMoves} 只按走法形状与蹩腿塞眼生成，不判将帅安全；
 * {@link #generateLegalMoves} 在其基础上试走并过滤掉送将的着法。
 *
 * <p>不生成「将帅吃将帅」的照面着法：照面在对局里不允许出现，检查由
 * {@link Position#isAttacked(int, int)} 负责。
 */
public final class MoveGen
{
    /** 单方着法上限：车炮各 17、马 8、兵 3、仕相各 4、将 4，远小于 256。 */
    public static final int MAX_MOVES = 256;

    private MoveGen()
    {
    }

    /** Function: 生成伪合法着法，返回写入个数。 */
    public static int generatePseudoMoves(Position pos, int[] buffer)
    {
        int count = 0;
        int color = pos.side();
        for (int square = 0; square < Position.CELLS; square++)
        {
            int piece = pos.at(square);
            if (piece == Position.EMPTY || Position.colorOf(piece) != color)
            {
                continue;
            }
            count = addPieceMoves(pos, square, piece, buffer, count);
        }
        return count;
    }

    /** Function: 生成完全合法着法，返回写入个数。 */
    public static int generateLegalMoves(Position pos, int[] buffer)
    {
        int count = generatePseudoMoves(pos, buffer);
        int legal = 0;
        int color = pos.side();
        for (int i = 0; i < count; i++)
        {
            int move = buffer[i];
            int captured = pos.make(move);
            boolean safe = !pos.isChecked(color);
            pos.unmake(move, captured);
            if (safe)
            {
                buffer[legal++] = move;
            }
        }
        return legal;
    }

    private static int addPieceMoves(Position pos, int square, int piece, int[] buffer, int count)
    {
        int row = square / Position.COLS;
        int col = square % Position.COLS;
        int color = Position.colorOf(piece);

        switch (Position.typeOf(piece))
        {
            case Position.CHARIOT:
                return addChariotMoves(pos, row, col, color, buffer, count);
            case Position.CANNON:
                return addCannonMoves(pos, row, col, color, buffer, count);
            case Position.HORSE:
                return addHorseMoves(pos, row, col, color, buffer, count);
            case Position.ELEPHANT:
                return addElephantMoves(pos, row, col, color, buffer, count);
            case Position.ADVISOR:
                return addAdvisorMoves(pos, row, col, color, buffer, count);
            case Position.GENERAL:
                return addGeneralMoves(pos, row, col, color, buffer, count);
            case Position.SOLDIER:
                return addSoldierMoves(pos, row, col, color, buffer, count);
            default:
                return count;
        }
    }

    private static int addChariotMoves(Position pos, int row, int col, int color,
                                       int[] buffer, int count)
    {
        for (int d = 0; d < 4; d++)
        {
            int r = row + RAY_DR[d];
            int c = col + RAY_DC[d];
            while (Position.inside(r, c))
            {
                int target = pos.at(r, c);
                if (target == Position.EMPTY)
                {
                    buffer[count++] = Position.moveOf(row * 9 + col, r * 9 + c);
                }
                else
                {
                    if (Position.colorOf(target) != color)
                    {
                        buffer[count++] = Position.moveOf(row * 9 + col, r * 9 + c);
                    }
                    break;
                }
                r += RAY_DR[d];
                c += RAY_DC[d];
            }
        }
        return count;
    }

    private static int addCannonMoves(Position pos, int row, int col, int color,
                                      int[] buffer, int count)
    {
        for (int d = 0; d < 4; d++)
        {
            int r = row + RAY_DR[d];
            int c = col + RAY_DC[d];
            // 第一段：不吃子的平移
            while (Position.inside(r, c) && pos.at(r, c) == Position.EMPTY)
            {
                buffer[count++] = Position.moveOf(row * 9 + col, r * 9 + c);
                r += RAY_DR[d];
                c += RAY_DC[d];
            }
            if (!Position.inside(r, c))
            {
                continue;
            }
            // 遇到炮架，越过它找第一个子
            r += RAY_DR[d];
            c += RAY_DC[d];
            while (Position.inside(r, c))
            {
                int target = pos.at(r, c);
                if (target != Position.EMPTY)
                {
                    if (Position.colorOf(target) != color)
                    {
                        buffer[count++] = Position.moveOf(row * 9 + col, r * 9 + c);
                    }
                    break;
                }
                r += RAY_DR[d];
                c += RAY_DC[d];
            }
        }
        return count;
    }

    private static int addHorseMoves(Position pos, int row, int col, int color,
                                     int[] buffer, int count)
    {
        for (int k = 0; k < 8; k++)
        {
            int r = row + HORSE_DR[k];
            int c = col + HORSE_DC[k];
            if (!Position.inside(r, c))
            {
                continue;
            }
            int legR = row + HORSE_LEG_DR[k];
            int legC = col + HORSE_LEG_DC[k];
            if (pos.at(legR, legC) != Position.EMPTY)
            {
                continue;
            }
            int target = pos.at(r, c);
            if (target == Position.EMPTY || Position.colorOf(target) != color)
            {
                buffer[count++] = Position.moveOf(row * 9 + col, r * 9 + c);
            }
        }
        return count;
    }

    private static int addElephantMoves(Position pos, int row, int col, int color,
                                        int[] buffer, int count)
    {
        for (int d = 0; d < 4; d++)
        {
            int r = row + ELEPHANT_DR[d];
            int c = col + ELEPHANT_DC[d];
            if (!Position.inside(r, c))
            {
                continue;
            }
            // 相不过河
            if (color == Position.RED ? r < 5 : r > 4)
            {
                continue;
            }
            if (pos.at(row + ELEPHANT_DR[d] / 2, col + ELEPHANT_DC[d] / 2) != Position.EMPTY)
            {
                continue;
            }
            int target = pos.at(r, c);
            if (target == Position.EMPTY || Position.colorOf(target) != color)
            {
                buffer[count++] = Position.moveOf(row * 9 + col, r * 9 + c);
            }
        }
        return count;
    }

    private static int addAdvisorMoves(Position pos, int row, int col, int color,
                                       int[] buffer, int count)
    {
        for (int d = 0; d < 4; d++)
        {
            int r = row + DIAGONAL_DR[d];
            int c = col + DIAGONAL_DC[d];
            if (!inPalace(r, c, color))
            {
                continue;
            }
            int target = pos.at(r, c);
            if (target == Position.EMPTY || Position.colorOf(target) != color)
            {
                buffer[count++] = Position.moveOf(row * 9 + col, r * 9 + c);
            }
        }
        return count;
    }

    private static int addGeneralMoves(Position pos, int row, int col, int color,
                                       int[] buffer, int count)
    {
        for (int d = 0; d < 4; d++)
        {
            int r = row + RAY_DR[d];
            int c = col + RAY_DC[d];
            if (!inPalace(r, c, color))
            {
                continue;
            }
            int target = pos.at(r, c);
            if (target == Position.EMPTY || Position.colorOf(target) != color)
            {
                buffer[count++] = Position.moveOf(row * 9 + col, r * 9 + c);
            }
        }
        return count;
    }

    private static int addSoldierMoves(Position pos, int row, int col, int color,
                                       int[] buffer, int count)
    {
        int forward = color == Position.RED ? -1 : 1;
        int r = row + forward;
        if (Position.inside(r, col))
        {
            int target = pos.at(r, col);
            if (target == Position.EMPTY || Position.colorOf(target) != color)
            {
                buffer[count++] = Position.moveOf(row * 9 + col, r * 9 + col);
            }
        }
        boolean crossed = color == Position.RED ? row <= 4 : row >= 5;
        if (!crossed)
        {
            return count;
        }
        for (int dc = -1; dc <= 1; dc += 2)
        {
            int c = col + dc;
            if (!Position.inside(row, c))
            {
                continue;
            }
            int target = pos.at(row, c);
            if (target == Position.EMPTY || Position.colorOf(target) != color)
            {
                buffer[count++] = Position.moveOf(row * 9 + col, row * 9 + c);
            }
        }
        return count;
    }

    private static boolean inPalace(int row, int col, int color)
    {
        if (col < 3 || col > 5)
        {
            return false;
        }
        return color == Position.RED ? row >= 7 && row <= 9 : row >= 0 && row <= 2;
    }

    private static final int[] RAY_DR = {-1, 1, 0, 0};
    private static final int[] RAY_DC = {0, 0, -1, 1};
    private static final int[] DIAGONAL_DR = {-1, 1, -1, 1};
    private static final int[] DIAGONAL_DC = {-1, -1, 1, 1};
    private static final int[] ELEPHANT_DR = {-2, -2, 2, 2};
    private static final int[] ELEPHANT_DC = {-2, 2, -2, 2};

    private static final int[] HORSE_DR = {-2, -2, -1, -1, 1, 1, 2, 2};
    private static final int[] HORSE_DC = {-1, 1, -2, 2, -2, 2, -1, 1};
    private static final int[] HORSE_LEG_DR = {-1, -1, 0, 0, 0, 0, 1, 1};
    private static final int[] HORSE_LEG_DC = {0, 0, -1, 1, -1, 1, 0, 0};
}
