package framework;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

/**
 * Function: 把一个 double 属性从当前值线性/缓动插值到目标值。
 *
 * 首帧写入起始值(进度 0), 末帧写入目标值(进度 1), 共 {@code totalFrame + 1} 帧。
 */
public class ValueTween extends Animation
{
    private final DoubleConsumer setter;
    private final double from, to;
    private final long totalFrame;
    private EasingCurve easing = new EasingCurve(EasingCurve.LINEAR);

    public ValueTween(DoubleSupplier getter, DoubleConsumer setter, double to, long totalFrame)
    {
        this.setter = setter;
        this.from = getter.getAsDouble();
        this.to = to;
        this.totalFrame = Math.max(1, totalFrame);
        setEndByFrame(frameLimit());
    }

    public ValueTween by(EasingCurve.Curve easingFunction)
    {
        this.easing = new EasingCurve(easingFunction);
        return this;
    }

    /** Function: 进度 = (帧号 - 1) / 总帧数, 使首帧为 0、末帧为 1。 */
    @Override
    protected void onFrame(int frameIndex)
    {
        double t = (frameIndex - 1) / (double) totalFrame;
        t = Math.min(1, t);
        setter.accept(from + (to - from) * easing.apply(t));
    }

    /** Function: 结束帧数 = 总帧数 + 1, 因为首帧写的是进度 0。 */
    private int frameLimit()
    {
        return (int) Math.min(Integer.MAX_VALUE, totalFrame + 1);
    }
}
