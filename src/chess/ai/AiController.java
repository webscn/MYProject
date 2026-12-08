package chess.ai;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import javax.swing.SwingUtilities;

import chess.ai.uci.Engine;
import chess.ai.uci.PikafishEngine;

/**
 * Function: 对局中的 AI 决策控制器 —— 只关心"黑方回合由谁、怎么算", 不碰棋盘渲染。
 *
 * <p>Caller: GameScene 构造时 new 一个, 新局/读档/落子/回档时通知它。
 */
public final class AiController
{
    private static final int AI_MAX_REJECTED_STREAK = 2;
    private static final int AI_MAX_FAILURES = 1;

    /** 控制器与对局之间的最小契约: 只读取局面, 并把算出的着法交回棋盘落子。 */
    public interface Context
    {
        int[][] board();

        boolean redTurn();

        List<AiPlayer.PastPosition> past();

        boolean gameOver();

        /** 在 EDT 上落子, 返回这一着是否真的改变了棋谱。 */
        boolean applyMove(int[] move);
    }

    private final Context context;
    /** 引擎工厂：游戏系统注入它来切换引擎；默认 Pikafish，reset 后可重新创建新实例。 */
    private Supplier<Engine> engineFactory = PikafishEngine::new;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(task ->
    {
        Thread thread = new Thread(task, "chess-ai");
        thread.setDaemon(true);
        return thread;
    });

    private volatile boolean enabled = false;
    private volatile boolean thinking = false;
    private Engine engine;
    private long boardVersion;
    private int rejectedStreak;
    /** AI 算棋抛异常的次数, 只允许重试一次; 棋盘变化后归零。 */
    private int failureCount;

    public AiController(Context context)
    {
        this.context = context;
    }

    /** 摆一副新棋盘: 作废旧结果, 清掉连击计数(不动 thinking, 与旧代码 placePieces 一致)。 */
    public void newBoard()
    {
        boardVersion++;
        rejectedStreak = 0;
        failureCount = 0;
    }

    /** 棋盘局势变化(落子): 作废还没回来的 AI 结果。 */
    public void boardChanged()
    {
        boardVersion++;
        failureCount = 0;
    }

    /** 整局复位: 关闭 AI、打断算棋并回到新局面。 */
    public void reset()
    {
        enabled = false;
        thinking = false;
        if (engine != null)
        {
            engine.close();
            engine = null;
        }
        newBoard();
    }

    public void setEnabled(boolean value)
    {
        enabled = value;
        if (value)
        {
            maybeRun(); 
        }
    }

    public boolean isEnabled()
    {
        return enabled;
    }

    /** 注入引擎工厂以切换 AI 实现；传入 null 时回退到默认 Pikafish。 */
    public void setEngineFactory(Supplier<Engine> factory)
    {
        this.engineFactory = factory != null ? factory : PikafishEngine::new;
    }

    /** 轮到黑方且 AI 空闲时, 在后台算一步; 结果回 EDT 落子。 */
    public void maybeRun()
    {
        if (!enabled || thinking || context.gameOver() || executor.isShutdown() || context.redTurn())
        {
            return;
        }
        final long version = boardVersion;
        final int[][] snapshot = context.board();
        final List<AiPlayer.PastPosition> past = context.past();
        thinking = true;
        executor.execute(() ->
        {
            int[] move;
            try
            {
                move = requireEngine().bestMove(snapshot, false, past);
            }
            catch (Throwable failure)
            {
                failure.printStackTrace();
                SwingUtilities.invokeLater(() ->
                {
                    thinking = false;
                    // 只重试一次: 引擎若在同一局面上稳定抛异常, 立刻重试会变成死循环。
                    if (failureCount++ < AI_MAX_FAILURES)
                    {
                        maybeRun();
                    }
                });
                return;
            }
            SwingUtilities.invokeLater(() -> apply(move, version));
        });
    }

    private Engine requireEngine()
    {
        if (engine == null)
        {
            engine = engineFactory.get();
        }
        return engine;
    }

    /**
     * Function: 回 EDT 落子; 棋盘已被玩家/存档改过就丢弃这次结果。
     *
     * <p>校验两件事: ①结果是否属于当前局面(版本号); ②规则是否真的接受了这一着。
     * 任一条不满足就重算一次, 避免「AI 想了但棋盘没动」导致之后再也不走。
     */
    private void apply(int[] move, long version)
    {
        thinking = false;
        if (version != boardVersion || !enabled || context.gameOver())
        {
            maybeRun();
            return;
        }
        if (move == null)
        {
            return;
        }
        if (context.applyMove(move))
        {
            rejectedStreak = 0;
            return;
        }
        if (++rejectedStreak <= AI_MAX_REJECTED_STREAK)
        {
            maybeRun();
            return;
        }
        rejectedStreak = 0;
        System.err.println("AI 的着法连续被规则拒绝, 放弃本回合");
    }
}
