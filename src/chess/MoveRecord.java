package chess;
/** Function: 一手棋: 谁走、着法文本、这手之后的棋盘、之后轮到谁
 *  <p>Caller: GameScene.history; 回档与存档都吃它
 *  <p>Note: 坐标式: 列 a-i 从左到右, 行 1-10 从红底线往上数 */
public record MoveRecord(boolean red, String text, int[][] board, boolean redTurnAfter)
{

    public static MoveRecord fromMove(int[][] before, int fromRow, int fromCol, int toRow, int toCol, boolean capture, int[][] after, boolean redTurnAfter)
    {
        String piece = PieceGlyphs.glyphOf(before[fromRow][fromCol]);
        String text = piece + " " + cellTextOf(fromCol, fromRow) + (capture ? "×" : "→") + cellTextOf(toCol, toRow);
        return new MoveRecord(!redTurnAfter, text, after, redTurnAfter);
    }

    private static String cellTextOf(int col, int row)
    {
        return String.valueOf((char) ('a' + col)) + (10 - row);
    }
}
