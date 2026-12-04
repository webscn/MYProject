package framework;

import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Function: 动画基类。持有帧计数、结束条件与结束回调, 子类只实现"本帧做什么"。
 *
 * 结束条件有两类, 可单独设置也可同时设置, 先满足者生效:
 * <ul>
 *   <li>{@link #setEndByFrame(int)} —— 播满指定帧数后结束;</li>
 *   <li>{@link #setEndWhen(BooleanSupplier)} —— 每帧询问一次, 返回 true 时结束。</li>
 * </ul>
 * 两者都不设置即为永续动画, 只能由 {@code Node.removeAnimations*} 或结束条件收尾。
 */
public abstract class Animation
{
    private int frameIndex;
    private int endFrameLimit;
    private BooleanSupplier endCondition;
    private Runnable onFinish = () -> {};
    private boolean done;

    /** Function: 设置"播满总帧数后结束"; 参数必须大于 0。 */
    public final Animation setEndByFrame(int totalFrames)
    {
        if (totalFrames <= 0) throw new IllegalArgumentException("totalFrames 必须大于 0, 实际为 " + totalFrames);
        this.endFrameLimit = totalFrames;
        return this;
    }

    /** Function: 设置"每帧询问一次的结束条件", 返回 true 时结束; 传 null 表示不检查。 */
    public final Animation setEndWhen(BooleanSupplier condition)
    {
        this.endCondition = condition;
        return this;
    }

    /** Function: 设置结束回调, 每实例一份, 只会触发一次; 用于播音效、解锁输入等副作用。 */
    public final Animation setOnFinish(Runnable onFinish)
    {
        this.onFinish = Objects.requireNonNull(onFinish, "onFinish");
        return this;
    }

    /** Function: 是否已播完; 播完后 AnimationTrack 会在该帧回收。 */
    public final boolean done()
    {
        return done;
    }

    /** Function: 已经执行的帧数, 首帧执行时为 1。 */
    public final int getFrameIndex()
    {
        return frameIndex;
    }

    /** Function: 由 AnimationTrack 每帧调用一次——递增帧号、执行本帧、判定结束。业务不要直接调。 */
    final void advance()
    {
        if (done) 
            return;
        frameIndex++;
        onFrame(frameIndex);
        if (endFrameLimit > 0 && frameIndex >= endFrameLimit)
            markDone();
        else if (endCondition != null && endCondition.getAsBoolean())
            markDone();
    }

    /** Function: 本帧的行为, 子类在这里改值或推进自身计时。 */
    protected abstract void onFrame(int frameIndex);

    /** Function: 标记结束并触发结束回调; 幂等, 重复调用只触发一次回调。 */
    protected final void markDone()
    {
        if (done) return;
        done = true;
        onFinish.run();
    }

    /** Function: 释放资源; 无资源可释放的动画留空即可。 */
    public void dispose()
    {
    }
}
