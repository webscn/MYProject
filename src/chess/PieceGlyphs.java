package chess;
public final class PieceGlyphs
{
    private static final char[] RED = "車馬相仕帥仕相馬車炮炮兵兵兵兵兵".toCharArray();
    private static final char[] BLACK = "車馬象士將士象馬車炮炮卒卒卒卒卒".toCharArray();
    private PieceGlyphs()
    {
    }
    public static String glyphOf(int id)
    {
        if (id <= 0 || id > 32)
        {
            return "";
        }
        return String.valueOf(id < 17 ? RED[(id - 1) % 16] : BLACK[(id - 17) % 16]);
    }
}
