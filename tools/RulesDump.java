import chess.Rules;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

/**
 * Function: 把 Rules 的判定结果批量导出成文本，供 trainer/diff_test.py 与 Python 规则做差分对比。
 * Caller: trainer/diff_test.py（子进程，stdin/stdout 行协议）。
 *
 * 输入每行: side 后跟 90 个整数（board[0][0]..board[9][8]），side=1 表示红方走。
 * 输出每行: side|checkedRed|checkedBlack|mateRed|mateBlack|staleRed|staleBlack|n|m1;m2;...
 *   其中 move 为 "fr,fc,tr,tc"；mateX 表示"轮到 X 走且已被将死"。
 */
public class RulesDump
{
    public static void main(String[] args) throws IOException
    {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
        StringBuilder out = new StringBuilder();
        String line;
        while ((line = in.readLine()) != null)
        {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#"))
            {
                continue;
            }
            StringTokenizer st = new StringTokenizer(line);
            boolean side = "1".equals(st.nextToken());
            int[][] board = new int[10][9];
            for (int r = 0; r < 10; r++)
            {
                for (int c = 0; c < 9; c++)
                {
                    board[r][c] = Integer.parseInt(st.nextToken());
                }
            }
            out.setLength(0);
            out.append(side ? 1 : 0).append('|');
            out.append(Rules.isChecked(board, true) ? 1 : 0).append('|');
            out.append(Rules.isChecked(board, false) ? 1 : 0).append('|');
            out.append(Rules.isCheckmate(board, true) ? 1 : 0).append('|');
            out.append(Rules.isCheckmate(board, false) ? 1 : 0).append('|');
            out.append(Rules.isStalemate(board, true) ? 1 : 0).append('|');
            out.append(Rules.isStalemate(board, false) ? 1 : 0).append('|');

            StringBuilder moves = new StringBuilder();
            int count = 0;
            for (int fr = 0; fr < 10; fr++)
            {
                for (int fc = 0; fc < 9; fc++)
                {
                    int id = board[fr][fc];
                    if (id == 0 || (id < 17) != side)
                    {
                        continue;
                    }
                    for (int tr = 0; tr < 10; tr++)
                    {
                        for (int tc = 0; tc < 9; tc++)
                        {
                            if (!Rules.isLegal(board, fr, fc, tr, tc))
                            {
                                continue;
                            }
                            if (count++ > 0)
                            {
                                moves.append(';');
                            }
                            moves.append(fr).append(',').append(fc).append(',')
                                 .append(tr).append(',').append(tc);
                        }
                    }
                }
            }
            out.append(count).append('|').append(moves);
            System.out.println(out.toString());
        }
    }
}
