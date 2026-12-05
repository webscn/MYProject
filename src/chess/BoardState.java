package chess;

import java.util.function.Consumer;

/**
 * Function: 棋盘的唯一持有者与唯一写入口 —— 只负责换子、翻回合、发事件。
 * 不查规则(由 BoardLogic 拦)、不持选中态、不回滚。
 */
public class BoardState
{
    /** Function: 一次成功走子后发给订阅方的事件; before/after 是走子前后的完整棋盘快照。 */
    public record MoveEvent(int fromRow, int fromCol, int toRow, int toCol, int moverId, int capturedId,
                            boolean moverRed, int[][] before, int[][] after)
    {
    }

    private int[][] board = new int[10][9];
    private boolean redTurn = true;
    private Consumer<MoveEvent> onMove = event -> { };

    
    /** Function: 订阅走子事件; 传 null 等同于取消订阅。 */
    public void setOnMove(Consumer<MoveEvent> listener)
    {
        onMove = listener == null ? event -> { } : listener;
    }

    /** Function: 只读查询某格的棋子 id, 0 表示空。 */
    public int pieceAt(int row, int col)
    {
        return board[row][col];
    }

    /** Function: 当前棋盘的独立副本(深拷贝), 供存档与记谱使用。 */
    public int[][] snapshot()
    {
        int[][] copy = new int[10][9];
        for (int row = 0; row < 10; row++)
        {
            System.arraycopy(board[row], 0, copy[row], 0, 9);
        }
        return copy;
    }

    public boolean isRedTurn()
    {
        return redTurn;
    }

    /** Function: 包内只读访问 —— 规则判定需要原数组, 不对外暴露。 */
    int[][] board()
    {
        return board;
    }

    /** Function: 用给定布局重置棋盘(拷贝而非接管引用), 开局与读档共用。 */
    public void resetWith(int[][] layout, boolean redFirst)
    {
        for (int row = 0; row < 10; row++)
        {
            System.arraycopy(layout[row], 0, board[row], 0, 9);
        }
        redTurn = redFirst;
    }

    /**
     * Function: 落子 —— 唯一写入口。调用方必须先确认合法性(断言兜底),
     * 落子后翻转回合并广播 MoveEvent。
     */
    public void move(int fromRow, int fromCol, int toRow, int toCol)
    {
        assert Rules.isLegal(board, fromRow, fromCol, toRow, toCol) : "非法走子必须由 BoardLogic 拦截";
        int moverId = board[fromRow][fromCol];
        int capturedId = board[toRow][toCol];
        boolean moverRed = redTurn;
        int[][] before = snapshot();
        board[toRow][toCol] = moverId;
        board[fromRow][fromCol] = 0;
        redTurn = !redTurn;
        onMove.accept(new MoveEvent(fromRow, fromCol, toRow, toCol, moverId, capturedId, moverRed, before, snapshot()));
    }
}
