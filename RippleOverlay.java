import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.util.function.DoubleSupplier;
public final class RippleOverlay implements Animation
{
    private final Pair center;
    private final double from, to;
    private final long totalFrame;
    private long presentFrame;
    private final int paintKey;
    private Easing easing;
    private boolean done; public boolean done(){return done; }
    private double t;
    /** Function: 构造涟漪（getter 读初始半径, center 为宿主局部坐标）
     *  <p>Caller: GameSystem LPRESS 分支 */
    public RippleOverlay(DoubleSupplier getter, Pair center, double toRadium, long totalFrame, int paintKey)
    {
        this.center = center;
        this.from = getter.getAsDouble();
        this.to = toRadium;
        this.presentFrame = 0;
        this.totalFrame = Math.max(1, totalFrame);
        this.paintKey = paintKey;
        this.easing = new Easing(Easing.EASE_OUT_QUAD);
    }
    /** Function: 换缓动曲线
     *  <p>Caller: 调用点链式 */
    public Animation by(Easing.EasingFunction function)
    {
        easing = new Easing(function);
        return this;
    }
    /** Function: 推进一帧
     *  <p>Caller: Animator.tick */
    public void tick()
    {
        t = presentFrame / (double) totalFrame;
        t = Math.min(1, t);
        t = Math.max(0, t);
        if (t >= 1)
            done = true;
        else
            presentFrame++;
    }
    /** Function: 无宿主资源, 空
     *  <p>Caller: Animator 摘除时 */
    public void dispose() {}
    /** Function: 画涟漪圆
     *  <p>Caller: Node.paint 的 animator.overlay(g2) */
    public void overlay(Graphics2D g)
    {
        double r = from + (to - from) * easing.ease(t);
        g.setPaint(Theme.getPaint(paintKey));
        g.fill(new Ellipse2D.Double(center.x() - r, center.y() - r, 2 * r, 2 * r));
    }
}