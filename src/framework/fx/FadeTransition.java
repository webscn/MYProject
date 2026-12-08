package framework.fx;

import framework.OverlayAnimation;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
import java.util.Objects;

/**
 * Function: 全屏黑幕过渡——先淡出到全黑, 保持若干帧(此时调用 swap 换场景), 再淡入。
 *
 * 帧号语义: 第 1 帧开始变暗, 第 {@code outFrame} 帧接近全黑, 第 {@code outFrame + 1} 帧
 * 调用 {@code swap}, 之后保持 {@code holdFrame} 帧全黑, 最后 {@code inFrame} 帧淡入。
 */
public final class FadeTransition extends OverlayAnimation implements SwapTransition
{
    private final long outFrame, holdFrame, inFrame;
    private Runnable swap = () -> {};
    private boolean swapped;

    public FadeTransition(long outFrame, long holdFrame, long inFrame)
    {
        this.outFrame = Math.max(1, outFrame);
        this.holdFrame = Math.max(0, holdFrame);
        this.inFrame = Math.max(1, inFrame);
        setEndByFrame((int) Math.min(Integer.MAX_VALUE, totalFrame()));
    }

    /** Function: 设置"黑幕盖住屏幕的那一刻"要执行的动作(通常是切换场景内容)。 */
    public FadeTransition setSwap(Runnable swap)
    {
        this.swap = Objects.requireNonNull(swap, "swap");
        return this;
    }

    private long totalFrame()
    {
        return outFrame + holdFrame + inFrame;
    }

    private double alphaAt(long f)
    {
        if (f < outFrame)
            return f / (double) outFrame;
        if (f < outFrame + holdFrame)
            return 1;
        double t = (f - outFrame - holdFrame) / (double) inFrame;
        return 1 - Math.min(1, t);
    }

    /** Function: 屏幕刚被黑幕完全盖住的那一帧换场景, 早一帧会露出旧画面、晚一帧会卡住。 */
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
        double a = alphaAt(getFrameIndex());
        if (a <= 0) return;
        Rectangle clip = g.getClipBounds();
        double w = clip != null ? clip.width : 1000;
        double h = clip != null ? clip.height : 1000;
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, a)));
            g2.setColor(Color.BLACK);
            g2.fill(new Rectangle2D.Double(0, 0, w, h));
        }
        finally
        {
            g2.dispose();
        }
    }
}
