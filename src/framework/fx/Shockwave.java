package framework.fx;

import framework.EasingCurve;
import framework.OverlayAnimation;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;

/**
 * Function: 吃子冲击波 —— 一圈粗环快速外扩 + 中心一次短促白闪, 比 RipplePulse 更猛, 一次性播放。
 * 是 OverlayAnimation, 不进 elements, 不改命中区; 渐变与颜色表按档预建, 逐帧零分配。
 * Caller: GameScene 吃子时与被吃棋子的 ScatterBurst 并列挂在同一 host 上。
 */
public final class Shockwave extends OverlayAnimation
{
    private static final int DURATION = 26;
    private static final int ALPHA_STEPS = 20;
    private static final double MAX_RADIUS = 90;
    private static final float RING_STROKE = 4.5f;
    private final Color[] ringShades;
    private final Color[] flashShades;
    private final Ellipse2D.Double ring = new Ellipse2D.Double();
    private final Ellipse2D.Double flash = new Ellipse2D.Double();
    private final double maxRadius;

    public Shockwave(Color tint)
    {
        if (tint == null) throw new IllegalArgumentException("冲击波色调不能为空");
        ringShades = new Color[ALPHA_STEPS];
        flashShades = new Color[ALPHA_STEPS];
        for (int i = 0; i < ALPHA_STEPS; i++)
        {
            int a = Math.round(230 * (i + 1) / (float) ALPHA_STEPS);
            ringShades[i] = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), a);
            int fa = Math.round(150 * (i + 1) / (float) ALPHA_STEPS);
            flashShades[i] = new Color(255, 248, 225, fa);
        }
        this.maxRadius = MAX_RADIUS;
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
        double eased = EasingCurve.EASE_OUT_QUAD.apply(t);
        double radius = 8 + (maxRadius - 8) * eased;
        int ringStep = Math.min(ALPHA_STEPS - 1, (int) Math.round((1 - t) * (ALPHA_STEPS - 1)));
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setStroke(new BasicStroke(RING_STROKE));
            layer.setColor(ringShades[ringStep]);
            ring.setFrame(-radius, -radius, radius * 2, radius * 2);
            layer.draw(ring);
            double flashT = Math.min(1.0, t / 0.28);
            if (flashT < 1)
            {
                double flashRadius = 40 * (1 - flashT) + 10;
                int flashStep = Math.min(ALPHA_STEPS - 1, (int) Math.round((1 - flashT) * (ALPHA_STEPS - 1)));
                layer.setColor(flashShades[flashStep]);
                flash.setFrame(-flashRadius, -flashRadius, flashRadius * 2, flashRadius * 2);
                layer.fill(flash);
            }
        }
        finally
        {
            layer.dispose();
        }
    }
}
