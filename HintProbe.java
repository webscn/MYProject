import java.lang.reflect.Field;
public class HintProbe
{
    public static void main(String[] args) throws Exception
    {
        GameSystem.initial();
        GameSystem sys = GameSystem.getInstance();
        Field f = GameSystem.class.getDeclaredField("boardData");
        f.setAccessible(true);
        int[][] board = (int[][]) f.get(sys);
        int zeros = 0;
        for (int fr = 0; fr < 10; fr++)
        {
            for (int fc = 0; fc < 9; fc++)
            {
                int id = board[fr][fc];
                if (id == 0)
                {
                    continue;
                }
                int count = 0;
                for (int tr = 0; tr < 10; tr++)
                {
                    for (int tc = 0; tc < 9; tc++)
                    {
                        if (tr == fr && tc == fc)
                        {
                            continue;
                        }
                        if (board[tr][tc] != 0 && (board[tr][tc] < 17) == (id < 17))
                        {
                            continue;
                        }
                        if (!Rules.canReach(board, fr, fc, tr, tc))
                        {
                            continue;
                        }
                        count++;
                    }
                }
                if (count == 0)
                {
                    zeros++;
                    System.out.println("ZERO: id=" + id + " at (" + fr + "," + fc + ") type=" + (id - 1) % 16);
                }
            }
        }
        System.out.println("zero-count pieces: " + zeros + " / 32");
    }
}
