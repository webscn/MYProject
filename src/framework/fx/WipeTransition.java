package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;

/**
 * Function: 擦除过渡 —— 一条实色横带自上而下扫过屏幕, 扫到中点时换场, 播完即停。
 * <p>与 FadeTransition / CircleReveal 并列, 提供"整洁干脆"的换场语汇;
 * 只复用同一个 Rectangle2D, 逐帧零分配。
 * Caller: SceneManager.switchTo(name, transition)。
 */
public final class WipeTransition extends OverlayAnimation implements SwapTransition
{
    private final int outFrame;
    private final int inFrame;
    private final Color band;
    private final Rectangle2D.Double rect = new Rectangle2D.Double();
    private Runnable swap = () -> {};
    private boolean swapped;

    public WipeTransition(int outFrame, int inFrame, Color band)
    {
        this.outFrame = Math.max(1, outFrame);
        this.inFrame = Math.max(1, inFrame);
        this.band = band;
        setEndByFrame(this.outFrame + this.inFrame);
    }

    /** Function: 横带盖满屏幕那一刻要执行的动作。 */
    public WipeTransition setSwap(Runnable swap)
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
        int frame = getFrameIndex();
        double top;
        double bottom;
        if (frame <= outFrame)
        {
            double t = frame / (double) outFrame;
            top = 0;
            bottom = h * t;
        }
        else
        {
            double t = Math.min(1.0, (frame - outFrame) / (double) inFrame);
            top = h * t;
            bottom = h;
            if (top >= bottom) return;
        }
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setColor(band);
            rect.setRect(0, top, w, bottom - top);
            layer.fill(rect);
        }
        finally
        {
            layer.dispose();
        }
    }
}
