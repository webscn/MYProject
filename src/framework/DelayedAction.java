package framework;

import java.util.Objects;

/**
 * Function: 纯计时器——数满指定帧数后执行一次动作, 自身不改变任何属性、也不绘制。
 *
 * 动作由 {@link #setOnFinish} 携带, 构造时注入; 若之后再次调用 {@code setOnFinish},
 * 构造传入的动作会被覆盖。
 */
public class DelayedAction extends Animation
{
    public DelayedAction(long totalFrame, Runnable action)
    {
        long frames = Math.max(1, totalFrame);
        setEndByFrame((int) Math.min(Integer.MAX_VALUE, frames));
        setOnFinish(Objects.requireNonNull(action, "action"));
    }

    /** Function: 计时器不需要逐帧做事, 结束时由基类触发动作。 */
    @Override
    protected void onFrame(int frameIndex)
    {
    }
}
