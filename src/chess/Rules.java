package chess;
public class Rules
{
    public static boolean canReach(int[][] board, int fr, int fc, int tr, int tc)
    {
        if (fr == tr && fc == tc)
        {
            return false;
        }
        int piece = board[fr][fc];
        int target = board[tr][tc];
        if (target != 0 && (target < 17) == (piece < 17))
        {
            return false;
        }
        int type = (piece - 1) % 16;
        if (type >= 5 && type <= 8)
        {
            type = 8 - type;
        }
        else if (type == 10)
        {
            type = 9;
        }
        else if (type >= 12)
        {
            type = 11;
        }
                boolean red = piece < 17;
        int dr = tr - fr;
        int dc = tc - fc;
        switch (type) // 逻辑部分由AI整合
        {
            case 0:
            {
                if (fr != tr && fc != tc)
                {
                    return false;
                }
                return pathClear(board, fr, fc, tr, tc);
            }
            case 1:
            {
                if (!((Math.abs(dr) == 2 && Math.abs(dc) == 1) || (Math.abs(dr) == 1 && Math.abs(dc) == 2)))
                {
                    return false;
                }
                int legRow = fr + (Math.abs(dr) == 2 ? (dr > 0 ? 1 : -1) : 0);
                int legCol = fc + (Math.abs(dc) == 2 ? (dc > 0 ? 1 : -1) : 0);
                return board[legRow][legCol] == 0;
            }
            case 2:
            {
                if (Math.abs(dr) != 2 || Math.abs(dc) != 2)
                {
                    return false;
                }
                if (board[fr + dr / 2][fc + dc / 2] != 0)
                {
                    return false;
                }
                return red ? tr >= 5 : tr <= 4;
            }
            case 3:
            {
                if (Math.abs(dr) != 1 || Math.abs(dc) != 1)
                {
                    return false;
                }
                return inPalace(tr, tc, red);
            }
            case 4:
            {
                if (Math.abs(dr) + Math.abs(dc) != 1)
                {
                    return false;
                }
                return inPalace(tr, tc, red);
            }
            case 9:
            {
                if (fr != tr && fc != tc)
                {
                    return false;
                }
                if (board[tr][tc] == 0)
                {
                    return pathClear(board, fr, fc, tr, tc);
                }
                int screens = 0;
                if (fr == tr)
                {
                    for (int c = Math.min(fc, tc) + 1; c < Math.max(fc, tc); c++)
                    {
                        if (board[fr][c] != 0)
                        {
                            screens++;
                        }
                    }
                }
                else
                {
                    for (int r = Math.min(fr, tr) + 1; r < Math.max(fr, tr); r++)
                    {
                        if (board[r][fc] != 0)
                        {
                            screens++;
                        }
                    }
                }
                return screens == 1;
            }
            case 11:
            {
                if (dc == 0 && dr == (red ? -1 : 1))
                {
                    return true;
                }
                boolean crossed = red ? fr <= 4 : fr >= 5;
                return crossed && dr == 0 && Math.abs(dc) == 1;
            }
            default:
            {
                return false;
            }
        }
    }
    public static boolean isChecked(int[][] board, boolean red)
    {
        int[] general = generalAt(board, red);
        if (general == null)
        {
            return false;
        }
        int kr = general[0];
        int kc = general[1];
        int[] enemy = generalAt(board, !red);
        if (enemy != null && enemy[1] == kc && pathClear(board, enemy[0], kc, kr, kc))
        {
            return true;
        }
        for (int r = 0; r < 10; r++)
        {
            for (int c = 0; c < 9; c++)
            {
                int id = board[r][c];
                if (id == 0 || (id < 17) == red)
                {
                    continue;
                }
                if (canReach(board, r, c, kr, kc))
                {
                    return true;
                }
            }
        }
        return false;
    }
    public static boolean isLegal(int[][] board, int fr, int fc, int tr, int tc)
    {
        if (board[fr][fc] == 0 || !canReach(board, fr, fc, tr, tc))
        {
            return false;
        }
                boolean red = board[fr][fc] < 17;
        int mover = board[fr][fc];
        int victim = board[tr][tc];
        board[tr][tc] = mover;
        board[fr][fc] = 0;
        boolean bad = isChecked(board, red);
        board[fr][fc] = mover;
        board[tr][tc] = victim;
        return !bad;
    }
    public static boolean isCheckmate(int[][] board, boolean red)
    {
        return isChecked(board, red) && !hasAnyLegalMove(board, red);
    }
    public static boolean isStalemate(int[][] board, boolean red)
    {
        return !isChecked(board, red) && !hasAnyLegalMove(board, red);
    }
    public static boolean hasAnyLegalMove(int[][] board, boolean red)
    {
        for (int fr = 0; fr < 10; fr++)
        {
            for (int fc = 0; fc < 9; fc++)
            {
                int id = board[fr][fc];
                if (id == 0 || (id < 17) != red)
                {
                    continue;
                }
                for (int tr = 0; tr < 10; tr++)
                {
                    for (int tc = 0; tc < 9; tc++)
                    {
                        if (board[tr][tc] != 0 && (board[tr][tc] < 17) == red)
                        {
                            continue;
                        }
                        if (isLegal(board, fr, fc, tr, tc))
                        {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }
    private static int[] generalAt(int[][] board, boolean red)
    {
        for (int r = 0; r < 10; r++)
        {
            for (int c = 0; c < 9; c++)
            {
                int id = board[r][c];
                if (id == 0 || (id < 17) != red)
                {
                    continue;
                }
                int type = (id - 1) % 16;
                if (type >= 5 && type <= 8)
                {
                    type = 8 - type;
                }
                else if (type == 10)
                {
                    type = 9;
                }
                else if (type >= 12)
                {
                    type = 11;
                }
                if (type == 4)
                {
                    return new int[] { r, c };
                }
            }
        }
        return null;
    }
    private static boolean pathClear(int[][] board, int fr, int fc, int tr, int tc)
    {
        if (fr == tr)
        {
            for (int c = Math.min(fc, tc) + 1; c < Math.max(fc, tc); c++)
            {
                if (board[fr][c] != 0)
                {
                    return false;
                }
            }
        }
        else
        {
            for (int r = Math.min(fr, tr) + 1; r < Math.max(fr, tr); r++)
            {
                if (board[r][fc] != 0)
                {
                    return false;
                }
            }
        }
        return true;
    }
    private static boolean inPalace(int row, int col, boolean red)
    {
        if (col < 3 || col > 5)
        {
            return false;
        }
        return red ? row >= 7 : row <= 2;
    }
}
