import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
public final class FadeTransition implements Animation
{
    private final long outFrame, holdFrame, inFrame; // 淡出/黑场停留/淡入, 单位帧(10ms)
    private long frame = 0;
    private Runnable swap = () -> {};
    private Runnable onFinish = () -> {};
    private boolean swapped = false;
    private boolean done = false;
    public FadeTransition(long outFrame, long holdFrame, long inFrame)
    {
        this.outFrame = Math.max(1, outFrame);
        this.holdFrame = Math.max(0, holdFrame);
        this.inFrame = Math.max(1, inFrame);
    }
    public FadeTransition setSwap(Runnable swap) { this.swap = swap; return this; }
    public FadeTransition setOnFinish(Runnable onFinish) { this.onFinish = onFinish; return this; }
    public boolean done() { return done; }
    private double totalFrame() { return outFrame + holdFrame + inFrame; }
    private double alphaAt(long f) // 0=全透明 1=全黑
    {
        if (f < outFrame)
        {
            return f / (double) outFrame;
        }
        if (f < outFrame + holdFrame)
        {
            return 1;
        }
        double t = (f - outFrame - holdFrame) / (double) inFrame;
        return 1 - Math.min(1, t);
    }
    public void tick()
    {
        if (!swapped && frame >= outFrame) // 黑场最黑那一刻换树: 玩家看不见跳变
        {
            swapped = true;
            swap.run();
        }
        frame++;
        if (frame >= totalFrame())
        {
            done = true;
            onFinish.run();
        }
    }
    public void dispose() {}
    public void overlay(Graphics2D g) // 场景画完后被 overlayRoot 调, 盖在最上层
    {
        double a = alphaAt(frame);
        if (a <= 0)
        {
            return;
        }
        Rectangle clip = g.getClipBounds(); // 兜底: 没 clip 就铺一块够大的黑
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
