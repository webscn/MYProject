package framework.fx;

import framework.Animation;
import framework.EasingCurve;
import framework.GameConstants;
import framework.Node;
import framework.Vec2;

/**
 * Function: 落子弹跳 —— 棋子滑到目标格后做一次短促的纵向弹跳, 给落点一点"砸"的打击感。
 * 是普通 Animation: 自持节点引用, 每帧把纵向位移叠加写入该节点的 visualOffset, 结束后归零。
 * 不改元素也不改命中; 与落子的 VecTween 错峰启动(延迟 delay 帧), 两者叠加互不覆盖。
 * Caller: GameScene.onPieceMoved 在 animateMoveTo 之后调用 {@link #attachTo(Node, int)}。
 */
public final class PieceBounce extends Animation
{
    private static final int DURATION = GameConstants.PIECE_BOUNCE_DURATION_FRAMES;
    private static final double HEIGHT = GameConstants.PIECE_BOUNCE_HEIGHT;
    private static final EasingCurve.Curve UP = EasingCurve.EASE_OUT_QUAD;
    private static final EasingCurve.Curve DOWN = EasingCurve.EASE_IN_QUAD;
    private final Node target;
    private final int delay;

    /** Function: 造一个弹跳并在 delay 帧后附着到目标节点; delay 用来错开落子滑行动画。 */
    public PieceBounce(Node target, int delay)
    {
        if (target == null) throw new IllegalArgumentException("弹跳目标节点不能为空");
        this.target = target;
        this.delay = Math.max(0, delay);
        setEndByFrame(delay + DURATION);
    }

    /** Function: 附着到目标节点 —— 便捷工厂, 内部就是 addAnimation。 */
    public static void attachTo(Node target, int delay)
    {
        if (target != null) target.addAnimation(new PieceBounce(target, delay));
    }

    @Override
    protected void onFrame(int frameIndex)
    {
        int local = frameIndex - delay;
        if (local <= 0) return;
        double t = Math.min(1.0, local / (double) DURATION);
        double height = t < 0.5
                ? HEIGHT * UP.apply(t * 2)
                : HEIGHT * (1 - DOWN.apply((t - 0.5) * 2));
        Vec2 offset = target.getVisualOffset();
        target.setVisualOffset(new Vec2(offset.x(), -height));
    }

    /** Function: 动画结束后把位移归零, 避免残留。 */
    @Override
    public void dispose()
    {
        Vec2 offset = target.getVisualOffset();
        target.setVisualOffset(new Vec2(offset.x(), 0));
        super.dispose();
    }
}
