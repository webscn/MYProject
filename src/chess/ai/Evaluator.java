package chess.ai;

/**
 * Function: 局面评估。返回的是<b>行棋方视角</b>的分值，正数表示行棋方占优。
 *
 * <p>换成神经网络时只需换一个实现，搜索层不用动。
 */
public interface Evaluator
{
    /** Function: 评估当前局面，单位是"分"（1 分 = 0.01 兵）。 */
    int evaluate(Position position);
}
