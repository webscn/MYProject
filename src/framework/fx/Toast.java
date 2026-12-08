package framework.fx;

import framework.Animation;
import framework.EasingCurve;
import framework.GlassTheme;
import framework.Node;
import framework.UiFactory;
import framework.Vec2;
import framework.widget.GlassElement;
import framework.widget.ShapeElement;
import framework.widget.TextElement;
import framework.widget.TextLayout;

import java.util.Objects;

/**
 * Function: 轻提示 Toast —— 一张小纸条从上沿浮入、停一会儿再淡出, 播完自删。
 * <p>底与文字同装在一个容器节点里, 动画只驱动该容器的 position/opacity;
 * 结束回调把自己从父节点摘掉, 不留残影。
 * Caller: 任意场景调 {@link #show(Node, String, double, double, int)}。
 */
public final class Toast extends Animation
{
    private static final int SLIDE_FRAMES = 14;
    private static final int HOLD_FRAMES = 70;
    private static final int FADE_FRAMES = 16;
    private final Node host;
    private final double startY;
    private final double endY;

    private Toast(Node host, double startY, double endY)
    {
        this.host = Objects.requireNonNull(host, "host");
        this.startY = startY;
        this.endY = endY;
        setEndByFrame(SLIDE_FRAMES + HOLD_FRAMES + FADE_FRAMES);
    }

    @Override
    protected void onFrame(int frameIndex)
    {
        if (frameIndex > SLIDE_FRAMES + HOLD_FRAMES)
        {
            double t = (frameIndex - SLIDE_FRAMES - HOLD_FRAMES) / (double) FADE_FRAMES;
            host.setOpacity(1 - Math.min(1, t));
            return;
        }
        if (frameIndex <= SLIDE_FRAMES)
        {
            double t = EasingCurve.EASE_OUT_CUBIC.apply(frameIndex / (double) SLIDE_FRAMES);
            host.setPosition(new Vec2(host.getPosition().x(), startY + (endY - startY) * t));
            host.setOpacity(t);
        }
    }

    @Override
    public void dispose()
    {
        if (host.getParent() != null)
            host.getParent().removeChild(host);
    }

    /** Function: 造一张宽 260 的 Toast 纸条挂到 parent 上并立即播放。 */
    public static void show(Node parent, String text, double centerX, double topY, int paintKey)
    {
        Node plate = new Node();
        plate.setSize(new Vec2(260, 44));
        plate.setPosition(new Vec2(centerX - 130, topY));
        plate.setHitTestEnabled(false);
        plate.setOpacity(0);
        plate.addElement(new GlassElement(260, 44, GlassTheme.RADIUS_INNER));
        Node label = new Node();
        label.setSize(new Vec2(0, 0));
        label.setPosition(new Vec2(130, 22));
        label.addElement(new TextElement(new TextLayout(text, new Vec2(0, 0)), paintKey));
        plate.addChild(label);
        parent.addChild(plate);
        plate.addAnimation(new Toast(plate, topY - 40, topY));
    }
}
