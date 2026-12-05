package chess.ai;

/**
 * Function: 引擎内部局面。10×9 扁平棋盘、行棋方、将帅位置、着法撤销。
 *
 * <p>棋子编码与训练样本一致：0 空，1..7 红方 車馬相仕帥炮兵，8..14 黑方同序。
 * 格子下标 {@code sq = row * 9 + col}，{@code row = 0} 是黑方底线。
 *
 * <p>着法编码 {@code move = from * 90 + to}，两个方向都能解出 0..89 的格子号。
 */
public final class Position
{
    public static final int ROWS = 10;
    public static final int COLS = 9;
    public static final int CELLS = ROWS * COLS;

    public static final int RED = 0;
    public static final int BLACK = 1;
    public static final int EMPTY = 0;

    public static final int CHARIOT = 1;
    public static final int HORSE = 2;
    public static final int ELEPHANT = 3;
    public static final int ADVISOR = 4;
    public static final int GENERAL = 5;
    public static final int CANNON = 6;
    public static final int SOLDIER = 7;

    /** 开局局面（红方先行），perft 用。 */
    public static final String START_FEN =
            "rnbakabnr/9/1c5c1/p1p1p1p1p/9/9/P1P1P1P1P/1C5C1/9/RNBAKABNR w - - 0 1";

    private final int[] cells = new int[CELLS];
    private int side;
    private int redGeneral;
    private int blackGeneral;
    private long hash;

    public Position()
    {
        setFromFen(START_FEN);
    }

    /** Function: 棋子类型，去掉颜色，返回 1..7。 */
    public static int typeOf(int piece)
    {
        return piece <= 7 ? piece : piece - 7;
    }

    /** Function: 棋子所属方，0 红 1 黑；空子无意义。 */
    public static int colorOf(int piece)
    {
        return piece <= 7 ? RED : BLACK;
    }

    /** Function: 该格棋子。 */
    public int at(int square)
    {
        return cells[square];
    }

    public int at(int row, int col)
    {
        return cells[row * COLS + col];
    }

    public int side()
    {
        return side;
    }

    /** Function: 当前局面的 Zobrist 哈希，用作置换表键。 */
    public long hash()
    {
        return hash;
    }

    public int generalSquare(int color)
    {
        return color == RED ? redGeneral : blackGeneral;
    }

    /** Function: 着法起点格子号。 */
    public static int fromOf(int move)
    {
        return move / 90;
    }

    /** Function: 着法终点格子号。 */
    public static int toOf(int move)
    {
        return move % 90;
    }

    /** Function: 打包着法。 */
    public static int moveOf(int from, int to)
    {
        return from * 90 + to;
    }

    /** Function: 写一格，同步维护将帅位置与 Zobrist 哈希。 */
    public void set(int square, int piece)
    {
        hash ^= ZOBRIST[cells[square]][square];
        cells[square] = piece;
        hash ^= ZOBRIST[piece][square];
        if (piece == 5)
        {
            redGeneral = square;
        }
        else if (piece == 12)
        {
            blackGeneral = square;
        }
    }

    public void setSide(int newSide)
    {
        side = newSide;
    }

    /** Function: 从 FEN 载入。只认棋盘段与行棋方段。 */
    public void setFromFen(String fen)
    {
        java.util.Arrays.fill(cells, EMPTY);
        hash = 0L;
        String[] parts = fen.trim().split("\\s+");
        String[] rows = parts[0].split("/");
        if (rows.length != ROWS)
        {
            throw new IllegalArgumentException("FEN 行数不是 10: " + fen);
        }
        for (int row = 0; row < ROWS; row++)
        {
            int col = 0;
            for (char ch : rows[row].toCharArray())
            {
                if (ch >= '0' && ch <= '9')
                {
                    col += ch - '0';
                    continue;
                }
                set(row * COLS + col, pieceOfChar(ch));
                col++;
            }
            if (col != COLS)
            {
                throw new IllegalArgumentException("FEN 行宽不是 9: " + rows[row]);
            }
        }
        side = parts.length > 1 && parts[1].charAt(0) == 'b' ? BLACK : RED;
    }

    private static int pieceOfChar(char ch)
    {
        switch (ch)
        {
            case 'K': return 5;
            case 'A': return 4;
            case 'B': return 3;
            case 'N': return 2;
            case 'R': return 1;
            case 'C': return 6;
            case 'P': return 7;
            case 'k': return 12;
            case 'a': return 11;
            case 'b': return 10;
            case 'n': return 9;
            case 'r': return 8;
            case 'c': return 13;
            case 'p': return 14;
            default: throw new IllegalArgumentException("未知棋符: " + ch);
        }
    }

    /** Function: 走一步，返回被吃子（0 表示无）。不校验合法性。 */
    public int make(int move)
    {
        int from = fromOf(move);
        int to = toOf(move);
        int moving = cells[from];
        int captured = cells[to];
        cells[to] = moving;
        cells[from] = EMPTY;
        hash ^= ZOBRIST[moving][from] ^ ZOBRIST[moving][to];
        if (captured != EMPTY)
        {
            hash ^= ZOBRIST[captured][to];
        }
        hash ^= ZOBRIST_SIDE;
        if (moving == 5)
        {
            redGeneral = to;
        }
        else if (moving == 12)
        {
            blackGeneral = to;
        }
        side ^= 1;
        return captured;
    }

    /** Function: 撤销 {@link #make(int)}。 */
    public void unmake(int move, int captured)
    {
        int from = fromOf(move);
        int to = toOf(move);
        int moving = cells[to];
        cells[from] = moving;
        cells[to] = captured;
        hash ^= ZOBRIST[moving][from] ^ ZOBRIST[moving][to];
        if (captured != EMPTY)
        {
            hash ^= ZOBRIST[captured][to];
        }
        hash ^= ZOBRIST_SIDE;
        if (moving == 5)
        {
            redGeneral = from;
        }
        else if (moving == 12)
        {
            blackGeneral = from;
        }
        side ^= 1;
    }

    /**
     * Function: 某格是否被指定方攻击。用于将帅安全判定。
     *
     * <p>只考虑能威胁到将帅的兵种：車、炮、馬、兵卒、将帅（照面与贴脸）。相仕活动范围
     * 碰不到对方将帅，忽略。
     */
    public boolean isAttacked(int square, int byColor)
    {
        int row = square / COLS;
        int col = square % COLS;

        for (int d = 0; d < 4; d++)
        {
            int dr = DIAGONAL_DR[d];
            int dc = DIAGONAL_DC[d];
            int blockers = 0;
            int r = row + dr;
            int c = col + dc;
            while (inside(r, c))
            {
                int piece = cells[r * COLS + c];
                if (piece != EMPTY)
                {
                    if (colorOf(piece) == byColor)
                    {
                        int type = typeOf(piece);
                        if (blockers == 0 && (type == CHARIOT || type == GENERAL))
                        {
                            return true;
                        }
                        if (blockers == 1 && type == CANNON)
                        {
                            return true;
                        }
                    }
                    blockers++;
                    if (blockers >= 2)
                    {
                        break;
                    }
                }
                r += dr;
                c += dc;
            }
        }

        for (int k = 0; k < 8; k++)
        {
            int r = row + HORSE_TO_DR[k];
            int c = col + HORSE_TO_DC[k];
            if (!inside(r, c))
            {
                continue;
            }
            int piece = cells[r * COLS + c];
            if (piece == EMPTY || colorOf(piece) != byColor || typeOf(piece) != HORSE)
            {
                continue;
            }
            // 马腿是「马自己」旁边那一格, 必须从候选马的位置(row,col)推, 不能从目标格(r,c)推;
            // 从目标格推时, 目标在第 0 行会把马腿算到第 -1 行, 直接越界。
            int legR = row + HORSE_LEG_DR[k];
            int legC = col + HORSE_LEG_DC[k];
            if (!inside(legR, legC))
            {
                continue;
            }
            if (cells[legR * COLS + legC] == EMPTY)
            {
                return true;
            }
        }

        // 兵卒：红兵向上走，所以攻击 (row,col) 的红兵在 (row+1,col)
        int forwardRow = byColor == RED ? row + 1 : row - 1;
        if (inside(forwardRow, col))
        {
            int piece = cells[forwardRow * COLS + col];
            if (piece == (byColor == RED ? 7 : 14))
            {
                return true;
            }
        }
        for (int dc = -1; dc <= 1; dc += 2)
        {
            int c = col + dc;
            if (!inside(row, c))
            {
                continue;
            }
            int piece = cells[row * COLS + c];
            if (piece != (byColor == RED ? 7 : 14))
            {
                continue;
            }
            boolean crossed = byColor == RED ? row <= 4 : row >= 5;
            if (crossed)
            {
                return true;
            }
        }

        return false;
    }

    /** Function: 指定方是否被将军（含将帅照面）。 */
    public boolean isChecked(int color)
    {
        return isAttacked(generalSquare(color), color ^ 1);
    }

    public static boolean inside(int row, int col)
    {
        return row >= 0 && row < ROWS && col >= 0 && col < COLS;
    }

    /** Function: 调试用文本棋盘。 */
    @Override
    public String toString()
    {
        StringBuilder builder = new StringBuilder();
        for (int row = 0; row < ROWS; row++)
        {
            for (int col = 0; col < COLS; col++)
            {
                int piece = cells[row * COLS + col];
                builder.append(piece == EMPTY ? '.' : String.format("%02d", piece));
                builder.append(' ');
            }
            builder.append('\n');
        }
        builder.append(side == RED ? "红走" : "黑走").append('\n');
        return builder.toString();
    }

    /** Function: 导出 FEN，用于与 Pikafish 等外部引擎对接。 */
    public String toFen()
    {
        StringBuilder builder = new StringBuilder();
        for (int row = 0; row < ROWS; row++)
        {
            int blanks = 0;
            for (int col = 0; col < COLS; col++)
            {
                int piece = cells[row * COLS + col];
                if (piece == EMPTY)
                {
                    blanks++;
                    continue;
                }
                if (blanks > 0)
                {
                    builder.append(blanks);
                    blanks = 0;
                }
                builder.append(charOf(piece));
            }
            if (blanks > 0)
            {
                builder.append(blanks);
            }
            if (row < ROWS - 1)
            {
                builder.append('/');
            }
        }
        builder.append(' ').append(side == RED ? 'w' : 'b').append(" - - 0 1");
        return builder.toString();
    }

    private static char charOf(int piece)
    {
        switch (piece)
        {
            case 1: return 'R';
            case 2: return 'N';
            case 3: return 'B';
            case 4: return 'A';
            case 5: return 'K';
            case 6: return 'C';
            case 7: return 'P';
            case 8: return 'r';
            case 9: return 'n';
            case 10: return 'b';
            case 11: return 'a';
            case 12: return 'k';
            case 13: return 'c';
            case 14: return 'p';
            default: return '?';
        }
    }

    private static final long[][] ZOBRIST = new long[15][CELLS];
    private static final long ZOBRIST_SIDE;

    static
    {
        java.util.SplittableRandom random = new java.util.SplittableRandom(20261205L);
        for (int piece = 1; piece <= 14; piece++)
        {
            for (int square = 0; square < CELLS; square++)
            {
                ZOBRIST[piece][square] = random.nextLong();
            }
        }
        ZOBRIST_SIDE = random.nextLong();
    }

    private static final int[] DIAGONAL_DR = {-1, 1, 0, 0};
    private static final int[] DIAGONAL_DC = {0, 0, -1, 1};

    private static final int[] HORSE_TO_DR = {-2, -2, -1, -1, 1, 1, 2, 2};
    private static final int[] HORSE_TO_DC = {-1, 1, -2, 2, -2, 2, -1, 1};
    private static final int[] HORSE_LEG_DR = {-1, -1, 0, 0, 0, 0, 1, 1};
    private static final int[] HORSE_LEG_DC = {0, 0, -1, 1, -1, 1, 0, 0};
}
