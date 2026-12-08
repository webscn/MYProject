package framework.fx;

import framework.OverlayAnimation;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;

/**
 * Function: 选中棋子外圈的旋转光点环 —— 一圈细环加几颗沿环公转的光点, 永续播放。
 * 是 OverlayAnimation, 不进 elements, 不改命中区; 颜色表预建, 逐帧零分配。
 * 外部用 {@link #setActive(boolean)} 控制是否显示, 关闭时跳过绘制但动画继续走(相位不跳)。
 * Caller: ChessPieceNode 构造时挂一个, FOCUSED 时激活, 取消聚焦时关闭。
 */
public final class OrbitRing extends OverlayAnimation
{
    private static final int DOTS = 3;
    private static final int DOT_RADIUS = 3;
    private static final int RING_ALPHA_STEPS = 12;
    private final double radius;
    private final double center;
    private final Color ringColor;
    private final Color[] dotShades;
    private final Ellipse2D.Double ring = new Ellipse2D.Double();
    private final Ellipse2D.Double dot = new Ellipse2D.Double();
    private boolean active;

    public OrbitRing(double diameter, Color tint)
    {
        if (diameter <= 0) throw new IllegalArgumentException("轨道直径必须为正");
        if (tint == null) throw new IllegalArgumentException("轨道色调不能为空");
        this.radius = diameter * 0.62;
        this.center = diameter / 2.0;
        this.ringColor = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 90);
        dotShades = new Color[RING_ALPHA_STEPS];
        for (int i = 0; i < RING_ALPHA_STEPS; i++)
        {
            int alpha = Math.round(230 * (i + 1) / (float) RING_ALPHA_STEPS);
            dotShades[i] = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), alpha);
        }
    }

    /** Function: 是否显示轨道环; 只影响绘制, 不重置相位。 */
    public void setActive(boolean active)
    {
        this.active = active;
    }

    @Override
    protected void onFrame(int frameIndex)
    {
    }

    @Override
    public void overlay(Graphics2D g)
    {
        if (!active) return;
        double phase = getFrameIndex() * 0.05;
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setStroke(new BasicStroke(1f));
            layer.setColor(ringColor);
            ring.setFrame(center - radius, center - radius, radius * 2, radius * 2);
            layer.draw(ring);
            for (int i = 0; i < DOTS; i++)
            {
                double angle = phase + i * (Math.PI * 2 / DOTS);
                double x = center + Math.cos(angle) * radius;
                double y = center + Math.sin(angle) * radius;
                int step = (i * 3 + 4) % RING_ALPHA_STEPS;
                layer.setColor(dotShades[step]);
                dot.setFrame(x - DOT_RADIUS, y - DOT_RADIUS, DOT_RADIUS * 2, DOT_RADIUS * 2);
                layer.fill(dot);
            }
        }
        finally
        {
            layer.dispose();
        }
    }
}
