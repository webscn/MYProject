package chess;
public class BoardState
{
    public enum Outcome { IGNORED, DESELECTED, SELECTED, MOVED, CAPTURED }
    private int[][] board = new int[10][9];
        public int[][] getBoard(){return board;}
    private boolean redTurn = true;
        public boolean isRedTurn(){return redTurn;}
    private int selectedRow = -1; public int getSelectedRow(){return selectedRow;}
    private int selectedCol = -1; public int getSelectedCol(){return selectedCol;}
    private int fromRow = -1; public int getFromRow(){return fromRow;}
    private int fromCol = -1; public int getFromCol(){return fromCol;}
    private int toRow = -1; public int getToRow(){return toRow;}
    private int toCol = -1; public int getToCol(){return toCol;}
    private int capturedId = 0; public int getCapturedId(){return capturedId;}
    public void resetWith(int[][] initBoard, boolean redFirst)
    {
        board = initBoard;
        redTurn = redFirst;
        selectedRow = -1;
        selectedCol = -1;
    }
    public void restore(int[][] snapshot, boolean moverRed)
    {
        for (int r = 0; r < 10; r++)
        {
            System.arraycopy(snapshot[r], 0, board[r], 0, 9);
        }
        redTurn = moverRed;
        selectedRow = -1;
        selectedCol = -1;
        fromRow = -1;
        fromCol = -1;
        toRow = -1;
        toCol = -1;
        capturedId = 0;
    }
    public Outcome selectOrMoveAt(int row, int col)
    {
        int id = board[row][col];
        if (id != 0 && (id < 17) == redTurn)
        {
            selectedRow = row;
            selectedCol = col;
            return Outcome.SELECTED;
        }
        if (selectedRow == -1)
        {
            return Outcome.IGNORED;
        }
        if (!Rules.canReach(board, selectedRow, selectedCol, row, col))
        {
            selectedRow = -1;
            selectedCol = -1;
            return Outcome.DESELECTED;
        }
        fromRow = selectedRow;
        fromCol = selectedCol;
        toRow = row;
        toCol = col;
        capturedId = board[row][col];
        board[row][col] = board[fromRow][fromCol];
        board[fromRow][fromCol] = 0;
        selectedRow = -1;
        selectedCol = -1;
        redTurn = !redTurn;
        return capturedId == 0 ? Outcome.MOVED : Outcome.CAPTURED;
    }
}
