package chess;
import java.util.ArrayList;
import java.util.List;
public class BoardLogic // 数据层, 负责收集和输出数据
{
    public enum ClickResult { IGNORED, DESELECTED, SELECTED, ILLEGAL_MOVE, MOVED }
    public enum End { NONE, CHECKMATE, STALEMATE }
    private final BoardState board;
    private int selectedRow = -1;
    private int selectedCol = -1;
    public BoardLogic(BoardState board)
    {
        this.board = board;
    }
    public int getSelectedRow()
    {
        return selectedRow;
    }
    public int getSelectedCol()
    {
        return selectedCol;
    }

    public boolean hasSelection()
    {
        return selectedRow >= 0;
    }

    public void clearSelection()
    {
        selectedRow = -1;
        selectedCol = -1;
    }
    public ClickResult routeClick(int row, int col)
    {
        if (row < 0 || row > 9 || col < 0 || col > 8)
        {
            return ClickResult.IGNORED;
        }
        int id = board.pieceAt(row, col);
        if (id != 0 && (id < 17) == board.isRedTurn())
        {
            selectedRow = row;
            selectedCol = col;
            return ClickResult.SELECTED;
        }
        if (selectedRow < 0)
        {
            return ClickResult.IGNORED;
        }
        int[][] current = board.board();
        if (!Rules.canReach(current, selectedRow, selectedCol, row, col))
        {
            clearSelection();
            return ClickResult.DESELECTED;
        }
        if (!Rules.isLegal(current, selectedRow, selectedCol, row, col))
        {
            return ClickResult.ILLEGAL_MOVE;
        }
        board.move(selectedRow, selectedCol, row, col);
        clearSelection();
        return ClickResult.MOVED;
    }
    public boolean canMoveFrom(int fromRow, int fromCol, int row, int col)
    {
        return Rules.isLegal(board.board(), fromRow, fromCol, row, col);
    }
    public List<int[]> legalTargetsFrom(int fromRow, int fromCol)
    {
        List<int[]> targets = new ArrayList<>();
        int[][] current = board.board();
        for (int row = 0; row < 10; row++)
        {
            for (int col = 0; col < 9; col++)
            {
                if (row == fromRow && col == fromCol)
                {
                    continue;
                }
                int id = current[row][col];
                if (id != 0 && (id < 17) == (current[fromRow][fromCol] < 17))
                {
                    continue;
                }
                if (Rules.isLegal(current, fromRow, fromCol, row, col))
                {
                    targets.add(new int[]{row, col, id});
                }
            }
        }
        return targets;
    }
    public End judgeEnd()
    {
        int[][] current = board.board();
        boolean nextRed = board.isRedTurn();
        if (Rules.isCheckmate(current, nextRed))
        {
            return End.CHECKMATE;
        }
        if (Rules.isStalemate(current, nextRed))
        {
            return End.STALEMATE;
        }
        return End.NONE;
    }
}