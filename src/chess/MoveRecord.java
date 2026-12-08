package chess;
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
