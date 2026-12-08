package framework.fx;

import framework.Animation;
import framework.Clickable;
import framework.MouseAction;
import framework.Node;
import framework.Vec2;

import java.util.Objects;

/**
 * Function: 跟手磁吸 —— 指针悬停时按钮朝指针方向轻微浮动, 离开后缓动归位。
 * <p>永续 Animation: 自持目标节点引用, 每帧把 clamp 到 ±6 的指针偏移以 0.28 系数
 * 缓动写入 target 的 visualOffset; 只改绘制层偏移, 不影响布局位置与命中区。
 * Caller: MenuScene 读档/登录/退出按钮、LoginScene 确认/注册/返回按钮,
 * 由 {@link #attachTo(Node)} 一并注册指针事件。
 */
public final class MagnetPull extends Animation
{
    private static final double EDGE = 6;
    private static final double EASE = 0.28;
    private static final double EPS = 0.05;

    private final Node target;
    private double px;
    private double py;
    private double ox;
    private double oy;
    private boolean inside;

    public MagnetPull(Node target)
    {
        this.target = Objects.requireNonNull(target, "target");
    }

    /** Function: 把磁吸动画挂到目标节点并接管指针事件 —— 进入/移动记录指针, 离开失活。 */
    public static void attachTo(Node target)
    {
        Objects.requireNonNull(target, "target");
        MagnetPull pull = new MagnetPull(target);
        target.addAnimation("magnet", pull);
        if (target instanceof Clickable clickable)
        {
            clickable.addMouseReaction(pull::onPointer);
        }
    }
    public void onPointer(MouseAction action)
    {
        switch (action.action())
        {
            case ENTER ->
            {
                px = action.localX();
                py = action.localY();
                inside = true;
            }
            case NONE, LEFT_PRESS, LEFT_RELEASE, CLICK ->
            {
                px = action.localX();
                py = action.localY();
            }
            case EXIT -> inside = false;
            default ->
            {
            }
        }
    }

    @Override
    protected void onFrame(int frameIndex)
    {
        double gx = 0;
        double gy = 0;
        if (inside)
        {
            Vec2 size = target.getSize();
            gx = Math.max(-EDGE, Math.min(EDGE, px - size.x() / 2.0));
            gy = Math.max(-EDGE, Math.min(EDGE, py - size.y() / 2.0));
        }
        ox += (gx - ox) * EASE;
        oy += (gy - oy) * EASE;
        if (Math.abs(ox) < EPS && Math.abs(oy) < EPS)
        {
            if (gx == 0 && gy == 0 && (ox != 0 || oy != 0))
            {
                ox = 0;
                oy = 0;
                target.setVisualOffset(new Vec2(0, 0));
            }
            return;
        }
        target.setVisualOffset(new Vec2(ox, oy));
    }

    @Override
    public void dispose()
    {
        target.setVisualOffset(new Vec2(0, 0));
        super.dispose();
    }
}
