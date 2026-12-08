package chess.ai.uci;

import java.util.List;

import chess.ai.AiPlayer.PastPosition;

/**
 * Function: 对局用的一步棋决策接口。与外部引擎实现解耦，便于替换/测试。
 *
 * <p>约定与旧的 AiPlayer.choose 一致：传入棋盘快照与行棋方，返回
 * {fromRow, fromCol, toRow, toCol}；无着可走返回 null。历史局面供引擎做重复局面判断，
 * 实现方可忽略。
 */
public interface Engine
{
    int[] bestMove(int[][] board, boolean redTurn, List<PastPosition> history);

    /**
     * 评估一个局面，返回红方胜率百分比（0–100 整数，50 表示均势/数据缺失）。
     * WDL 由引擎的 UCI_ShowWDL 选项产出，是当前行棋方视角，实现方需换算成红方视角。
     * history 仅供重复局面判断，实现方可忽略（与 bestMove 一致）。
     */
    int evaluate(int[][] board, boolean redTurn, List<PastPosition> history);

    /** 释放引擎资源（关闭子进程），可重复调用。 */
    void close();
}
