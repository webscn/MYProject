package framework.fx;

import framework.Animation;
import framework.EasingCurve;
import framework.Node;
import framework.Vec2;

import java.util.Objects;

/**
 * Function: 穿透缩放 —— 节点先轻微放大再急剧缩小到消失, 用于"钻进"下一屏的转场感。
 * <p>只改 visualScaleMultiplier 与 opacity, 不动 position 与命中区;
 * 播完停在不可见状态, 由宿主自行 setVisible(false)。
 * Caller: MenuScene 卡片、SaveScene 列表卡片在离开时可选挂。
 */
public final class ZoomThrough extends Animation
{
    private static final int DURATION = 22;
    private static final double PEAK_SCALE = 1.06;
    private final Node target;

    public ZoomThrough(Node target)
    {
        this.target = Objects.requireNonNull(target, "target");
        setEndByFrame(DURATION);
    }

    @Override
    protected void onFrame(int frameIndex)
    {
        double t = Math.min(1.0, frameIndex / (double) DURATION);
        double scale;
        if (t < 0.3)
            scale = 1 + (PEAK_SCALE - 1) * EasingCurve.EASE_OUT_QUAD.apply(t / 0.3);
        else
            scale = PEAK_SCALE * (1 - EasingCurve.EASE_IN_CUBIC.apply((t - 0.3) / 0.7));
        target.setVisualScaleMultiplier(Math.max(0.01, scale));
        target.setOpacity(Math.max(0, 1 - t * t));
    }

    @Override
    public void dispose()
    {
        target.setVisualScaleMultiplier(1);
        target.setVisualOffset(new Vec2(0, 0));
    }

    /** Function: 造一个穿透缩放并挂到目标节点上播放。 */
    public static void playOn(Node target)
    {
        target.removeAnimationsOfType(ZoomThrough.class);
        target.addAnimation(new ZoomThrough(target));
    }
}
