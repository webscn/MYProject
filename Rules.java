public class Rules
{
    /** Function: 判定 fr,fc → tr,tc 是否符合该兵种走法; 只管走法本身, 吃己方/轮次归 BoardState
     *  <p>Caller: BoardState.click */
    public static boolean canReach(int[][] board, int fr, int fc, int tr, int tc)
    {
        if (fr == tr && fc == tc)
        {
            return false;
        }
        int type = (board[fr][fc] - 1) % 16;
        if (type >= 5 && type <= 8) // 同种第二颗(仕象马车): 8−type 折回第一颗的兵种
        {
            type = 8 - type;
        }
        else if (type == 10) // 第二颗炮
        {
            type = 9;
        }
        else if (type >= 12) // 第二到五颗兵卒
        {
            type = 11;
        }
        boolean red = board[fr][fc] < 17;
        int dr = tr - fr;
        int dc = tc - fc;
        switch (type)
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
                    return false; // 塞象眼
                }
                return red ? tr >= 5 : tr <= 4;
            }
            case 3: // 仕士: 斜一格, 不出九宫
            {
                if (Math.abs(dr) != 1 || Math.abs(dc) != 1)
                {
                    return false;
                }
                return inPalace(tr, tc, red);
            }
            case 4: // 帥將: 直一格, 不出九宫
            {
                if (Math.abs(dr) + Math.abs(dc) != 1)
                {
                    return false;
                }
                return inPalace(tr, tc, red);
            }
            case 9: // 炮: 直线; 不吃子路全空, 吃子恰好一个炮架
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
            case 11: // 兵卒: 过河前直行一格, 过河后可横移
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
    private static boolean pathClear(int[][] board, int fr, int fc, int tr, int tc)
    {
        if (fr == tr) // 横走
        {
            for (int c = Math.min(fc, tc) + 1; c < Math.max(fc, tc); c++)
            {
                if (board[fr][c] != 0)
                {
                    return false;
                }
            }
        }
        else // 竖走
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
    /** Function: 九宫: col 3..5, 红 row 7..9, 黑 row 0..2
     *  <p>Caller: canReach 仕士/帥將 */
    private static boolean inPalace(int row, int col, boolean red)
    {
        if (col < 3 || col > 5)
        {
            return false;
        }
        return red ? row >= 7 : row <= 2;
    }
}