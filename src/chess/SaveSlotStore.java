package chess;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
/** Function: 存档落盘/读取 —— 登录用户存 saves/registered/&lt;名字&gt;/slotN.sav,
 *  未登录存 saves/unregistered/slotN.sav; 纯文本, 无序列化依赖, 坏档返回 null。
 *  <p>Caller: GameRuntime(存档列表/进退对局) */
public final class SaveSlotStore
{
    public static final int VERSION = 4;
    public static final int MAX_SLOT = 99;
    /** Function: 存档根目录 —— 打包后跟着程序走(chess.home/app/saves), 命令行跑时用当前目录的 saves。 */
    private static Path resolveRoot()
    {
        String home = System.getProperty("chess.home");
        if (home != null && !home.isEmpty())
        {
            return Paths.get(home).resolve("saves");
        }
        return Paths.get("saves");
    }

    private static final Path ROOT = resolveRoot();
    private static final Path REGISTERED = ROOT.resolve("registered");
    private static final Path UNREGISTERED = ROOT.resolve("unregistered");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private SaveSlotStore()
    {
    }

    /** Function: 一局棋的最小真值集; board 编码与 boardData 一致(0 空, 1-16 红, 17-32 黑)
     *  <p>aiGame: 这档是不是人机局(玩家执红, AI 执黑); v3 及更早的档没有该字段, 读出来按双人局(false)处理 */
    public record Snapshot(int[][] board, boolean redTurn, String user, long savedAt, List<MoveRecord> history,
                           boolean aiGame)
    {
    }

    public static String formatSavedAt(long savedAt)
    {
        return TIME.format(Instant.ofEpochMilli(savedAt));
    }

    /** Function: 某个用户名对应的存档目录; 空名(未登录)归 unregistered。 */
    private static Path dirFor(String user)
    {
        if (user == null || user.isBlank())
        {
            return UNREGISTERED;
        }
        return REGISTERED.resolve(safeName(user));
    }

    /** Function: 名字里的非法路径字符换成下划线, 防止越出存档目录。 */
    private static String safeName(String user)
    {
        String trimmed = user.trim();
        StringBuilder out = new StringBuilder(trimmed.length());
        for (int i = 0; i < trimmed.length(); i++)
        {
            char c = trimmed.charAt(i);
            out.append("\\/:*?\"<>|".indexOf(c) >= 0 || Character.isISOControl(c) ? '_' : c);
        }
        String name = out.toString().trim();
        return name.isEmpty() ? "_" : name;
    }

    private static Path slotPath(int slot, String user)
    {
        return dirFor(user).resolve("slot" + slot + ".sav");
    }

    public static List<Integer> usedSlots(String user)
    {
        List<Integer> result = new ArrayList<>();
        for (int slot = 1; slot <= MAX_SLOT; slot++)
        {
            if (load(slot, user) != null)
            {
                result.add(slot);
            }
        }
        return result;
    }

    public static int nextFreeSlot(String user)
    {
        for (int slot = 1; slot <= MAX_SLOT; slot++)
        {
            if (!Files.exists(slotPath(slot, user)))
            {
                return slot;
            }
        }
        return 0;
    }

    public static Snapshot load(int slot, String user)
    {
        Path path = slotPath(slot, user);
        if (!Files.exists(path))
        {
            return null;
        }
        try
        {
            int version = 0;
            String documentUser = "";
            long savedAt = 0;
            boolean redTurn = true;
            boolean aiGame = false;
            int expectedMoves = -1;
            int[][] board = null;
            Map<Integer, String> moveLines = new TreeMap<>();
            for (String line : Files.readAllLines(path, StandardCharsets.UTF_8))
            {
                int eq = line.indexOf('=');
                if (eq <= 0)
                {
                    continue;
                }
                String key = line.substring(0, eq).trim();
                String value = line.substring(eq + 1).trim();
                switch (key)
                {
                    case "version":
                        version = parseInt(value, 0);
                        break;
                    case "user":
                        documentUser = value;
                        break;
                    case "savedAt":
                        savedAt = parseLong(value, 0);
                        break;
                    case "redTurn":
                        redTurn = Boolean.parseBoolean(value);
                        break;
                    case "ai":
                        aiGame = "1".equals(value) || "true".equalsIgnoreCase(value);
                        break;
                    case "moves":
                        expectedMoves = parseInt(value, -1);
                        break;
                    case "board":
                        board = parseBoard(value);
                        break;
                    default:
                        if (key.startsWith("move."))
                        {
                            moveLines.put(parseInt(key.substring(5), -1), value);
                        }
                        break;
                }
            }
            if (version < 1 || version > VERSION || board == null)
            {
                return null;
            }
            if (expectedMoves >= 0 && moveLines.size() != expectedMoves)
            {
                return null;
            }
            List<MoveRecord> history = new ArrayList<>();
            int index = 1;
            for (Map.Entry<Integer, String> entry : moveLines.entrySet())
            {
                if (entry.getKey() != index)
                {
                    return null;
                }
                MoveRecord record = parseMove(entry.getValue(), version >= 3);
                if (record == null)
                {
                    return null;
                }
                history.add(record);
                index++;
            }
            return new Snapshot(board, redTurn, documentUser, savedAt, history, aiGame);
        }
        catch (IOException | RuntimeException e)
        {
            return null;
        }
    }

    public static boolean save(int slot, Snapshot snapshot)
    {
        StringBuilder text = new StringBuilder();
        text.append("version=").append(VERSION).append('\n');
        text.append("user=").append(snapshot.user() == null ? "" : snapshot.user()).append('\n');
        text.append("savedAt=").append(snapshot.savedAt()).append('\n');
        text.append("moves=").append(snapshot.history().size()).append('\n');
        text.append("redTurn=").append(snapshot.redTurn()).append('\n');
        text.append("ai=").append(snapshot.aiGame() ? 1 : 0).append('\n');
        text.append("board=").append(boardText(snapshot.board())).append('\n');
        for (int i = 0; i < snapshot.history().size(); i++)
        {
            MoveRecord record = snapshot.history().get(i);
            text.append("move.").append(i + 1).append('=')
                    .append(record.red() ? 1 : 0).append(';')
                    .append(record.redTurnAfter() ? 1 : 0).append(';')
                    .append(record.text()).append(';')
                    .append(boardText(record.board())).append('\n');
        }
        try
        {
            Path path = slotPath(slot, snapshot.user());
            Files.createDirectories(path.getParent());
            Files.writeString(path, text.toString(), StandardCharsets.UTF_8);
            return true;
        }
        catch (IOException e)
        {
            return false;
        }
    }

    public static boolean deleteSlot(int slot, String user)
    {
        try
        {
            return Files.deleteIfExists(slotPath(slot, user));
        }
        catch (IOException e)
        {
            return false;
        }
    }

    private static String boardText(int[][] board)
    {
        StringBuilder text = new StringBuilder();
        for (int r = 0; r < 10; r++)
        {
            for (int c = 0; c < 9; c++)
            {
                if (r > 0 || c > 0)
                {
                    text.append(',');
                }
                text.append(board[r][c]);
            }
        }
        return text.toString();
    }

    private static MoveRecord parseMove(String value, boolean explicitTurn)
    {
        String[] parts = value.split(";", explicitTurn ? 4 : 3);
        if (parts.length != (explicitTurn ? 4 : 3))
        {
            return null;
        }
        int textIndex = explicitTurn ? 2 : 1;
        int[][] board = parseBoard(parts[textIndex + 1].trim());
        if (board == null)
        {
            return null;
        }
        boolean red = "1".equals(parts[0].trim());
        boolean redTurnAfter = explicitTurn ? "1".equals(parts[1].trim()) : !red;
        return new MoveRecord(red, parts[textIndex], board, redTurnAfter);
    }

    private static int parseInt(String value, int fallback)
    {
        try
        {
            return Integer.parseInt(value);
        }
        catch (NumberFormatException e)
        {
            return fallback;
        }
    }

    private static long parseLong(String value, long fallback)
    {
        try
        {
            return Long.parseLong(value);
        }
        catch (NumberFormatException e)
        {
            return fallback;
        }
    }

    private static int[][] parseBoard(String value)
    {
        String[] cells = value.split(",");
        if (cells.length != 90)
        {
            return null;
        }
        int[][] board = new int[10][9];
        for (int i = 0; i < 90; i++)
        {
            board[i / 9][i % 9] = parseInt(cells[i].trim(), 0);
        }
        return board;
    }
}
