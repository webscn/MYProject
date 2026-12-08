package chess.ai.uci;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import chess.ai.AiPlayer.PastPosition;
import chess.ai.BoardBridge;

/**
 * Function: 用 Pikafish UCI 引擎代替自研搜索，只对局落子，不碰棋盘渲染。
 *
 * <p>懒启动一个常驻子进程，走标准 UCI 会话：uci / isready / position fen / go movetime，
 * 读 bestmove 后换算成游戏坐标。引擎与 nnue 权重同目录，进程工作目录设为引擎目录。
 */
public final class PikafishEngine implements Engine
{
    /** Windows 发行版固定这个文件名; Linux 各发行版按 CPU 指令集分开命名, 用前缀扫描兜底。 */
    private static final String WINDOWS_EXE = "Pikafish-Windows-x86-64-universal.exe";
    private static final boolean ON_WINDOWS = System.getProperty("os.name", "").toLowerCase().contains("win");
    private static final long MOVE_TIME_MILLIS = 1000L;
    /** 胜率评估用更短的搜索时间：每步一次，太长会拖慢落子节奏。 */
    private static final long EVAL_TIME_MILLIS = 300L;
    private static final long HANDSHAKE_TIMEOUT_MILLIS = 8000L;
    private static final long MOVE_TIMEOUT_MILLIS = MOVE_TIME_MILLIS + 8000L;
    private static final long EVAL_TIMEOUT_MILLIS = EVAL_TIME_MILLIS + 8000L;
    private static final String EOF = "<<pikafish-eof>>";

    private final BlockingQueue<String> lines = new LinkedBlockingQueue<>();
    private final ExecutorService readerExecutor = Executors.newSingleThreadExecutor(task ->
    {
        Thread thread = new Thread(task, "pikafish-reader");
        thread.setDaemon(true);
        return thread;
    });

    private Process process;
    private BufferedReader reader;
    private BufferedWriter writer;

    public PikafishEngine()
    {
        Runtime.getRuntime().addShutdownHook(new Thread(this::close, "pikafish-shutdown"));
    }

    @Override
    public synchronized int[] bestMove(int[][] board, boolean redTurn, List<PastPosition> history)
    {
        try
        {
            ensureStarted();
            String fen = BoardBridge.toEngine(board, redTurn).toFen();
            command("position fen " + fen);
            command("go movetime " + MOVE_TIME_MILLIS);
            String best = readUntil("bestmove", MOVE_TIMEOUT_MILLIS);
            return parseUci(best);
        }
        catch (IOException | RuntimeException failure)
        {
            // 子进程坏掉时丢弃它，下次调用重新起，避免一直拿死进程算棋。
            destroyProcess();
            throw new IllegalStateException("Pikafish 算棋失败", failure);
        }
    }

    /**
     * 评估局面并返回红方胜率百分比（0–100）。用 UCI_ShowWDL 产出的 wdl W D L
     * （千分比、当前行棋方视角），换算成红方视角；解析失败回退 50（均势）。
     */
    @Override
    public synchronized int evaluate(int[][] board, boolean redTurn, List<PastPosition> history)
    {
        try
        {
            ensureStarted();
            String fen = BoardBridge.toEngine(board, redTurn).toFen();
            command("position fen " + fen);
            command("go movetime " + EVAL_TIME_MILLIS);
            SearchResult result = readSearch("bestmove", EVAL_TIMEOUT_MILLIS, null);
            int[] wdl = lastWdl(result.infoLines());
            if (wdl == null)
            {
                return 50;
            }
            // wdl 是行棋方视角：红行棋时 W=红胜、L=红负；黑行棋时反过来。
            int redW = redTurn ? wdl[0] : wdl[2];
            int draw = wdl[1];
            int perMille = redW * 2 + draw; // 2*(W + D/2) = 千分比的两倍
            return Math.max(0, Math.min(100, (perMille + 10) / 20)); // 四舍五入到百分比
        }
        catch (IOException | RuntimeException failure)
        {
            destroyProcess();
            throw new IllegalStateException("Pikafish 评估失败", failure);
        }
    }

    /** 一次搜索的汇总：终止行（bestmove）+ 期间所有 info 行。 */
    private record SearchResult(String terminal, List<String> infoLines) {}

    private void ensureStarted() throws IOException
    {
        if (process != null && process.isAlive())
        {
            return;
        }
        destroyProcess();
        File exe = locateEngine();
        if (exe == null)
        {
            throw new IOException("找不到 Pikafish 可执行文件, 应放在 temp/tools/pikafish/ 下");
        }
        lines.clear();
        ProcessBuilder builder = new ProcessBuilder(exe.getAbsolutePath());
        builder.directory(exe.getParentFile());
        builder.redirectErrorStream(true);
        process = builder.start();
        reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.US_ASCII));
        writer = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.US_ASCII));
        readerExecutor.submit(this::pumpLines);

        command("uci");
        readUntil("uciok", HANDSHAKE_TIMEOUT_MILLIS);
        command("setoption name UCI_ShowWDL value true");
        command("isready");
        readUntil("readyok", HANDSHAKE_TIMEOUT_MILLIS);
    }

    /** 单独线程把引擎 stdout 推进队列；EOF 时放哨兵，让等待方立刻失败而不是卡死。 */
    private void pumpLines()
    {
        try
        {
            String line;
            while ((line = reader.readLine()) != null)
            {
                lines.add(line);
            }
        }
        catch (IOException ignored)
        {
            // 进程被关闭时 readLine 抛异常属正常收尾。
        }
        finally
        {
            lines.add(EOF);
        }
    }

    /** Function: 在「工作目录」和「程序目录(chess.home)」两处的 pikafish 子目录里找引擎。
     *  <p>Windows 认固定文件名; Linux 发行版按 bmi2/avx2/vnni 分档命名, 所以退而扫描文件名前缀。 */
    private File locateEngine()
    {
        for (File dir : engineDirs())
        {
            File exact = new File(dir, WINDOWS_EXE);
            if (exact.isFile())
            {
                return exact.getAbsoluteFile();
            }
            File[] candidates = dir.listFiles(f -> f.isFile() && f.getName().startsWith("Pikafish"));
            if (candidates != null && candidates.length > 0)
            {
                return candidates[0].getAbsoluteFile();
            }
        }
        return null;
    }

    /** 引擎可能待的两个位置: 打包后跟着程序走, 命令行跑时在项目根。 */
    private List<File> engineDirs()
    {
        List<File> dirs = new ArrayList<>(2);
        String home = System.getProperty("chess.home");
        if (home != null && !home.isEmpty())
        {
            dirs.add(new File(new File(home, "temp/tools/pikafish"), "."));
            dirs.add(new File(home, "tools/pikafish"));
        }
        dirs.add(new File("temp/tools/pikafish"));
        dirs.add(new File("tools/pikafish"));
        return dirs;
    }

    private void command(String line) throws IOException
    {
        writer.write(line);
        writer.newLine();
        writer.flush();
    }

    /** 逐条取队列里的行，直到某行以 prefix 开头，返回该整行；超时/EOF 则报错。 */
    private String readUntil(String prefix, long timeoutMillis) throws IOException
    {
        return readSearch(prefix, timeoutMillis, null).terminal();
    }

    /**
     * 读到终止行（prefix）为止，收集期间的 info 行。
     * infoSink 非 null 时每读到一条 info 就追加进去（用于 WDL 解析）。
     */
    private SearchResult readSearch(String prefix, long timeoutMillis, List<String> infoSink) throws IOException
    {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        List<String> infos = infoSink != null ? infoSink : new ArrayList<>();
        while (true)
        {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0)
            {
                throw new IOException("等待 Pikafish 的 " + prefix + " 超时");
            }
            String line;
            try
            {
                line = lines.poll(remaining, TimeUnit.NANOSECONDS);
            }
            catch (InterruptedException interrupted)
            {
                Thread.currentThread().interrupt();
                throw new IOException("等待 Pikafish 被中断", interrupted);
            }
            if (line == null)
            {
                throw new IOException("等待 Pikafish 的 " + prefix + " 超时");
            }
            if (line.equals(EOF) || line.startsWith("process exit"))
            {
                throw new IOException("Pikafish 进程提前退出");
            }
            if (line.startsWith("info"))
            {
                infos.add(line);
            }
            if (line.startsWith(prefix))
            {
                return new SearchResult(line, infos);
            }
        }
    }

    /** 从 info 行里抽最后一条含 "wdl W D L" 的，返回 {W,D,L} 千分比；无则 null。 */
    private static int[] lastWdl(List<String> infoLines)
    {
        int[] result = null;
        for (String line : infoLines)
        {
            String[] tokens = line.trim().split("\\s+");
            for (int i = 0; i + 3 < tokens.length; i++)
            {
                if (!tokens[i].equals("wdl"))
                {
                    continue;
                }
                try
                {
                    int w = Integer.parseInt(tokens[i + 1]);
                    int d = Integer.parseInt(tokens[i + 2]);
                    int l = Integer.parseInt(tokens[i + 3]);
                    if (w + d + l == 1000)
                    {
                        result = new int[]{w, d, l};
                    }
                }
                catch (NumberFormatException ignored)
                {
                    // 不是预期的 wdl 行，跳过。
                }
                break;
            }
        }
        return result;
    }

    /** 解析 bestmove 行：结果为 {fromRow, fromCol, toRow, toCol}；无着返回 null。 */
    private static int[] parseUci(String bestLine)
    {
        String[] tokens = bestLine.trim().split("\\s+");
        if (tokens.length < 2 || tokens[1].equals("(none)") || tokens[1].length() < 4)
        {
            return null;
        }
        String move = tokens[1];
        int fromCol = move.charAt(0) - 'a';
        int fromRank = move.charAt(1) - '0';
        int toCol = move.charAt(2) - 'a';
        int toRank = move.charAt(3) - '0';
        if (fromCol < 0 || fromCol > 8 || toCol < 0 || toCol > 8
                || fromRank < 0 || fromRank > 9 || toRank < 0 || toRank > 9)
        {
            return null;
        }
        // Pikafish 的 rank 自红方(下)向上 0..9，项目行 0 在顶且黑上红下 => row = 9 - rank。
        return new int[]{9 - fromRank, fromCol, 9 - toRank, toCol};
    }

    @Override
    public synchronized void close()
    {
        destroyProcess();
        readerExecutor.shutdownNow();
    }

    private void destroyProcess()
    {
        if (writer != null)
        {
            try
            {
                command("quit");
            }
            catch (IOException ignored)
            {
                // 进程可能已死，忽略即可。
            }
            writer = null;
        }
        reader = null;
        if (process != null)
        {
            try
            {
                if (!process.waitFor(2, TimeUnit.SECONDS))
                {
                    process.destroyForcibly();
                }
            }
            catch (InterruptedException interrupted)
            {
                process.destroyForcibly();
                Thread.currentThread().interrupt();
            }
            process = null;
        }
    }
}
