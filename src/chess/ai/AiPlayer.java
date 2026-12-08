package chess.ai;

/**
 * Function: 历史局面条目，供对局控制器与引擎实现做重复局面判断。
 *
 * <p>自研搜索移除后，AiPlayer 本身已不再使用；保留此嵌套 record 是因为
 * GameScene 与 uci 实现通过 {@code AiPlayer.PastPosition} 引用它，避免改动 AI 包以外的代码。
 */
public final class AiPlayer
{
    private AiPlayer()
    {
    }

    public record PastPosition(int[][] board, boolean redTurn)
    {
    }
}
