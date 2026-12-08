package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Ellipse2D;

/**
 * Function: 圆形揭示 —— 一圈实心圆从屏幕中心向外扩张直至盖满, 中途执行一次换场, 播完即停。
 * <p>与 FadeTransition 同构, 但用圆遮罩代替黑幕; 只复用同一个 Ellipse2D 实例, 零分配。
 * Caller: SceneManager.switchTo(name, transition) 传入本动画。
 */
public final class CircleReveal extends OverlayAnimation implements SwapTransition
{
    private final int outFrame;
    private final int inFrame;
    private final Color veil;
    private final Ellipse2D.Double disc = new Ellipse2D.Double();
    private Runnable swap = () -> {};
    private boolean swapped;
    private double fullRadius = -1;

    public CircleReveal(int outFrame, int inFrame, Color veil)
    {
        this.outFrame = Math.max(1, outFrame);
        this.inFrame = Math.max(1, inFrame);
        this.veil = veil;
        setEndByFrame(this.outFrame + this.inFrame);
    }

    /** Function: 圆盖住屏幕那一刻要执行的动作(通常是换场景内容)。 */
    public CircleReveal setSwap(Runnable swap)
    {
        this.swap = swap;
        return this;
    }

    @Override
    protected void onFrame(int frameIndex)
    {
        if (!swapped && frameIndex > outFrame)
        {
            swapped = true;
            swap.run();
        }
    }

    @Override
    public void overlay(Graphics2D g)
    {
        Rectangle clip = g.getClipBounds();
        double w = clip != null ? clip.width : 1000;
        double h = clip != null ? clip.height : 1000;
        if (fullRadius < 0)
            fullRadius = Math.hypot(w / 2.0, h / 2.0) + 8;
        int frame = getFrameIndex();
        double radius;
        int alpha;
        if (frame <= outFrame)
        {
            double t = frame / (double) outFrame;
            radius = fullRadius * (t * t * (3 - 2 * t));
            alpha = 235;
        }
        else
        {
            double t = Math.min(1.0, (frame - outFrame) / (double) inFrame);
            radius = fullRadius * (1 + t * 0.35);
            alpha = (int) Math.round(235 * Math.max(0, 1 - t));
            if (alpha <= 0) return;
        }
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setColor(new Color(veil.getRed(), veil.getGreen(), veil.getBlue(), alpha));
            disc.setFrame(w / 2.0 - radius, h / 2.0 - radius, radius * 2, radius * 2);
            layer.fill(disc);
        }
        finally
        {
            layer.dispose();
        }
    }
}
