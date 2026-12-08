package framework.fx;

import framework.EasingCurve;
import framework.OverlayAnimation;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;

/**
 * Function: 落子点扩散涟漪 —— 一圈半透明细环从落点向外扩张并淡出, 一次性播放。
 * 是 OverlayAnimation, 不进 elements, 不改命中区; 颜色表按透明度档预建, 逐帧零分配。
 * Caller: GameScene.onPieceMoved 在落点挂一个 host 节点承载本动画。
 */
public final class RipplePulse extends OverlayAnimation
{
    private static final int DURATION = 34;
    private static final int ALPHA_STEPS = 24;
    private static final double MAX_RADIUS = 46;
    private static final double START_RADIUS = 6;
    private static final float STROKE_WIDTH = 2.2f;
    private final Color[] shades;
    private final Ellipse2D.Double ring = new Ellipse2D.Double();
    private final double maxRadius;
    private final float strokeWidth;

    public RipplePulse(Color tint)
    {
        this(tint, MAX_RADIUS, STROKE_WIDTH);
    }

    public RipplePulse(Color tint, double maxRadius, float strokeWidth)
    {
        if (tint == null) throw new IllegalArgumentException("涟漪色调不能为空");
        this.maxRadius = maxRadius;
        this.strokeWidth = strokeWidth;
        shades = new Color[ALPHA_STEPS];
        for (int i = 0; i < ALPHA_STEPS; i++)
        {
            int alpha = Math.round(210 * (i + 1) / (float) ALPHA_STEPS);
            shades[i] = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), alpha);
        }
        setEndByFrame(DURATION);
    }

    @Override
    protected void onFrame(int frameIndex)
    {
    }

    @Override
    public void overlay(Graphics2D g)
    {
        double t = Math.min(1.0, getFrameIndex() / (double) DURATION);
        double eased = EasingCurve.EASE_OUT_CUBIC.apply(t);
        double radius = START_RADIUS + (maxRadius - START_RADIUS) * eased;
        double fade = 1 - t;
        int step = Math.min(ALPHA_STEPS - 1, (int) Math.round(fade * (ALPHA_STEPS - 1)));
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setStroke(new BasicStroke(strokeWidth));
            layer.setColor(shades[step]);
            ring.setFrame(-radius, -radius, radius * 2, radius * 2);
            layer.draw(ring);
        }
        finally
        {
            layer.dispose();
        }
    }
}
