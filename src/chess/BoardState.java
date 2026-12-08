package chess;
import java.util.function.Consumer;
public class BoardState
{
    public record MoveEvent(int fromRow, int fromCol, int toRow, int toCol, int moverId, int capturedId, boolean moverRed, int[][] before, int[][] after)
    {
    }
    private int[][] board = new int[10][9];
    private boolean redTurn = true;
    private Consumer<MoveEvent> onMove = event -> { };
    public void setOnMove(Consumer<MoveEvent> listener)
    {
        onMove = listener == null ? event -> { } : listener;
    }
    public int pieceAt(int row, int col)
    {
        return board[row][col];
    }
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
    int[][] board()
    {
        return board;
    }
    public void resetWith(int[][] layout, boolean redFirst)
    {
        for (int row = 0; row < 10; row++)
        {
            System.arraycopy(layout[row], 0, board[row], 0, 9);
        }
        redTurn = redFirst;
    }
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
