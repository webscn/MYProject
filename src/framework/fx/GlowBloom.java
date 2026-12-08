package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint.CycleMethod;
import java.awt.Paint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;

/**
 * Function: 一次性辉光绽放 —— 一小团柔光从挂点原点炸开再淡出, 一次性播放。
 * 是 OverlayAnimation, 不进 elements, 不改命中区; 渐变 Paint 按强度档预建, 逐帧零分配。
 * 注意: 柔光以节点局部原点 (0,0) 为中心, 调用方应把它挂在"原点即爆点"的节点上。
 * Caller: GameScene.spawnMoveEffects 挂在位于落点的 point-origin 节点上。
 */
public final class GlowBloom extends OverlayAnimation
{
    private static final int DURATION = 30;
    private static final int ALPHA_STEPS = 16;
    private static final float[] FRACTIONS = { 0f, 0.4f, 1f };
    private static final double MAX_SCALE = 1.4;
    private final Paint[] bloomPaints;
    private final Ellipse2D.Double shape = new Ellipse2D.Double();
    private final double baseRadius;

    public GlowBloom(double diameter, Color tint)
    {
        if (diameter <= 0) throw new IllegalArgumentException("辉光直径必须为正");
        if (tint == null) throw new IllegalArgumentException("辉光色调不能为空");
        this.baseRadius = diameter * 0.5;
        bloomPaints = new Paint[ALPHA_STEPS];
        Color clear = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 0);
        float gradientRadius = (float) (baseRadius * MAX_SCALE);
        for (int i = 0; i < ALPHA_STEPS; i++)
        {
            int alpha = Math.round(200 * (i + 1) / (float) ALPHA_STEPS);
            Color mid = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), alpha);
            bloomPaints[i] = new RadialGradientPaint(
                    0f, 0f, gradientRadius,
                    FRACTIONS,
                    new Color[] { clear, mid, clear },
                    CycleMethod.NO_CYCLE);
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
        double envelope = Math.sin(t * Math.PI);
        int step = Math.min(ALPHA_STEPS - 1, (int) Math.round(envelope * (ALPHA_STEPS - 1)));
        double r = baseRadius * (0.6 + t * 0.8);
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setPaint(bloomPaints[step]);
            shape.setFrame(-r, -r, r * 2, r * 2);
            layer.fill(shape);
        }
        finally
        {
            layer.dispose();
        }
    }
}
