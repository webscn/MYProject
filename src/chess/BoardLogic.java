package chess;

import java.util.ArrayList;
import java.util.List;

/**
 * Function: 内容层的决策者 —— 持有选中态, 决定一次点击是选子、换选、取消还是落子,
 * 并把规则判定收在这里, 不让 Rules 漏给表现层。
 */
public class BoardLogic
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

    /**
     * Function: 处理一次点击。点自己的子=选中/换选; 点非法目标=取消选中;
     * 点"能走到但会送将"的目标=ILLEGAL_MOVE 且保持选中(等价于旧版的回滚重选)。
     */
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

    /** Function: 表现层询问"这一格是否是选中子的合法落点"用, 不暴露 Rules。 */
    public boolean canMoveFrom(int fromRow, int fromCol, int row, int col)
    {
        return Rules.isLegal(board.board(), fromRow, fromCol, row, col);
    }

    /** Function: 选中子能合法落到的格子, 供提示层使用(每次选中变化算一次)。 */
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

    /** Function: 判断刚走完那一步之后, 轮到走棋的一方是否已被将死或困毙。 */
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
