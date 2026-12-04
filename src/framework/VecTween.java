package framework;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Function: 把一个 Vec2 属性从当前值插值到目标值; 与 {@link ValueTween} 同构, 只是值是二维的。
 */
public class VecTween extends Animation
{
    private final Consumer<Vec2> setter;
    private final Vec2 from, to;
    private final long totalFrame;
    private EasingCurve easing = new EasingCurve(EasingCurve.LINEAR);

    public VecTween(Supplier<Vec2> getter, Consumer<Vec2> setter, Vec2 to, long totalFrame)
    {
        this.setter = setter;
        this.from = getter.get();
        this.to = to;
        this.totalFrame = Math.max(1, totalFrame);
        setEndByFrame(frameLimit());
    }

    public VecTween by(EasingCurve.Curve easingFunction)
    {
        this.easing = new EasingCurve(easingFunction);
        return this;
    }

    @Override
    protected void onFrame(int frameIndex)
    {
        double t = (frameIndex - 1) / (double) totalFrame;
        t = Math.min(1, t);
        setter.accept(from.add((to.sub(from)).mul(easing.apply(t))));
    }

    private int frameLimit()
    {
        return (int) Math.min(Integer.MAX_VALUE, totalFrame + 1);
    }
}
