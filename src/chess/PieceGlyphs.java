package chess;

/** Function: 棋子编号(1-32)到汉字名的唯一真相表。
 *  <p>Caller: GameScene 建棋子; MoveRecord 记棋谱 */
public final class PieceGlyphs
{
    private static final char[] RED = "車馬相仕帥仕相馬車炮炮兵兵兵兵兵".toCharArray();
    private static final char[] BLACK = "車馬象士將士象馬車炮炮卒卒卒卒卒".toCharArray();

    private PieceGlyphs()
    {
    }

    /** 越界或空位返回空串(旧实现无边界检查, 现有调用点都保证 1-32, 行为不变) */
    public static String glyphOf(int id)
    {
        if (id <= 0 || id > 32)
        {
            return "";
        }
        return String.valueOf(id < 17 ? RED[(id - 1) % 16] : BLACK[(id - 17) % 16]);
    }
}
