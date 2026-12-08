import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import chess.ai.uci.Engine;
import chess.ai.uci.PikafishEngine;

public class PackProbe
{
    public static void main(String[] args) throws Exception
    {
        if (args.length > 0 && args[0].equals("paths"))
        {
            Method locate = PikafishEngine.class.getDeclaredMethod("locateEngine");
            locate.setAccessible(true);
            System.out.println("locateEngine -> " + locate.invoke(new PikafishEngine()));
            System.out.println("font ui24  -> " + framework.ThemePalette.getFont(0));
            System.out.println("font kai32 -> " + framework.ThemePalette.getFont(4));
            Field root = chess.SaveSlotStore.class.getDeclaredField("ROOT");
            root.setAccessible(true);
            System.out.println("saves ROOT -> " + root.get(null));
            return;
        }

        // 红方棋子 id: 1車 2馬 3相 4仕 5帥 6仕 7相 8馬 9車, 10/11炮, 12..16 兵; 黑方 +16。
        int[][] board = new int[10][9];
        board[0] = new int[]{17, 18, 19, 20, 21, 20, 19, 18, 17};
        board[2] = new int[]{0, 26, 0, 0, 0, 0, 0, 27, 0};
        board[3] = new int[]{28, 0, 29, 0, 30, 0, 31, 0, 32};
        board[6] = new int[]{12, 0, 13, 0, 14, 0, 15, 0, 16};
        board[7] = new int[]{0, 10, 0, 0, 0, 0, 0, 11, 0};
        board[9] = new int[]{1, 2, 3, 4, 5, 6, 7, 8, 9};

        Engine engine = new PikafishEngine();
        long t0 = System.currentTimeMillis();
        System.out.println("bestMove -> " + Arrays.toString(engine.bestMove(board, true, List.of())));
        System.out.println("  took " + (System.currentTimeMillis() - t0) + "ms");
        System.out.println("evaluate -> " + engine.evaluate(board, true, List.of()));
        engine.close();
    }
}
