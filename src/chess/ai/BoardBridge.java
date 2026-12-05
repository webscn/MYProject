package chess.ai;

import chess.BoardState;

/**
 * Function: 在游戏的 {@link BoardState} 和引擎的 {@link Position} 之间搬运局面。
 *
 * <p>两边棋子编码不同：游戏侧红 1..16、黑 17..32（同构 +16），引擎侧红 1..7、黑 8..14。
 * 棋盘方向一致（都是黑上红下），不需要翻转——这点错了会静默下成镜像棋。
 */
public final class BoardBridge
{
    /** 游戏棋子 id（1..16）到引擎棋子类型（1..7）的映射。 */
    private static final int[] RED_TYPE = {
            0, 1, 2, 3, 4, 5, 4, 3, 2, 1, 6, 6, 7, 7, 7, 7, 7
    };

    private BoardBridge()
    {
    }

    /** Function: 游戏局面 -> 引擎局面。 */
    public static Position toEngine(BoardState state)
    {
        return toEngine(state.snapshot(), state.isRedTurn());
    }

    /** Function: 棋盘快照 -> 引擎局面。快照是为了让工作线程不和 EDT 抢同一份可变数组。 */
    public static Position toEngine(int[][] board, boolean redTurn)
    {
        Position position = new Position();
        for (int row = 0; row < 10; row++)
        {
            for (int col = 0; col < 9; col++)
            {
                int id = board[row][col];
                if (id == 0)
                {
                    continue;
                }
                position.set(row * 9 + col, toEngineCode(id));
            }
        }
        position.setSide(redTurn ? Position.RED : Position.BLACK);
        return position;
    }

    /** Function: 引擎走法 from*90+to -> 游戏用的 {fromRow, fromCol, toRow, toCol}。 */
    public static int[] toGrid(int engineMove)
    {
        int from = engineMove / 90;
        int to = engineMove % 90;
        return new int[]{from / 9, from % 9, to / 9, to % 9};
    }

    /** Function: 游戏坐标 -> 引擎走法。 */
    public static int toEngineMove(int fromRow, int fromCol, int toRow, int toCol)
    {
        return (fromRow * 9 + fromCol) * 90 + (toRow * 9 + toCol);
    }

    private static int toEngineCode(int gameId)
    {
        if (gameId <= 16)
        {
            return RED_TYPE[gameId];
        }
        return RED_TYPE[gameId - 16] + 7;
    }
}
