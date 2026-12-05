package chess.ai;

import java.util.Locale;

/**
 * Function: 自对弈冒烟测试。双方同一引擎、同一深度，跑到将死或步数上限。
 *
 * <p>它不测棋力，测的是：走子/撤销在真实对局里不出错、将死能被识别、搜索不会卡死。
 */
public final class Match
{
    private static final String START_FEN = "rnbakabnr/9/1c5c1/p1p1p1p1p/9/9/P1P1P1P1P/1C5C1/9/RNBAKABNR w - - 0 1";

    private static final int MAX_PLIES = 300;

    private Match()
    {
    }

    public static void main(String[] args)
    {
        int depth = args.length > 0 ? Integer.parseInt(args[0]) : 4;
        int games = args.length > 1 ? Integer.parseInt(args[1]) : 1;

        Position position = new Position();
        Evaluator evaluator = new MaterialEvaluator();
        int[] moves = new int[MoveGen.MAX_MOVES];
        long started = System.nanoTime();

        for (int game = 1; game <= games; game++)
        {
            position.setFromFen(START_FEN);
            int plies = 0;
            String result = "步数上限";
            while (plies < MAX_PLIES)
            {
                int count = MoveGen.generateLegalMoves(position, moves);                if (count == 0)
                {
                    boolean checked = position.isChecked(position.side());
                    result = checked
                            ? (position.side() == Position.RED ? "黑胜" : "红胜")
                            : "和（无子可动）";
                    break;
                }
                Search search = new Search(position, evaluator);
                search.search(depth, 0L);
                int move = search.bestMove();
                if (move == 0)
                {
                    result = "搜索无着（异常）";
                    break;
                }
                position.make(move);
                plies++;
            }
            System.out.printf(Locale.ROOT, "game %d: %s, %d plies, fen=%s%n",
                    game, result, plies, position.toFen());
        }
        System.out.printf(Locale.ROOT, "总耗时 %d ms%n", (System.nanoTime() - started) / 1_000_000L);
    }
}
