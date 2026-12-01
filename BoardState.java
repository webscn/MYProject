public class BoardState
{
    public enum Outcome { IGNORED, DESELECTED, SELECTED, MOVED, CAPTURED }
    private int[][] board = new int[10][9]; // 0=空, 1-16 红方, 17-32 黑方; row 0=黑底线, row 9=红底线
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
    public void setup(int[][] initBoard, boolean redFirst)
    {
        board = initBoard;
        redTurn = redFirst;
        selectedRow = -1;
        selectedCol = -1;
    }
    public Outcome click(int row, int col)
    {
        int id = board[row][col];
        if (id != 0 && (id < 17) == redTurn) // 己方子: 选子/换选
        {
            selectedRow = row;
            selectedCol = col;
            return Outcome.SELECTED;
        }
        if (selectedRow == -1) // 无选中点空位/敌子: 不动
        {
            return Outcome.IGNORED;
        }
        if (!Rules.canReach(board, selectedRow, selectedCol, row, col)) // 不合法: 取消选中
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