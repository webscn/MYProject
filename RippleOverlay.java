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

    public Animation by(Easing.EasingFunction function)
    {
        easing = new Easing(function);
        return this;
    }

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
    public void dispose() {}
    public void overlay(Graphics2D g)
    {
        double r = from + (to - from) * easing.ease(t);
        g.setPaint(Theme.getPaint(paintKey));
        g.fill(new Ellipse2D.Double(center.x() - r, center.y() - r, 2 * r, 2 * r));
    }
}
