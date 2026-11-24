import java.util.function.DoubleSupplier;
import java.util.function.DoubleConsumer;
public class Tween implements Animation
{
    private final DoubleConsumer setter;
    private final double from, to;
    private final long totalFrame;
    private Easing easing;
    private long presentFrame;
    private boolean done; public boolean done(){return done; }
    public Tween(DoubleSupplier getter, DoubleConsumer setter, double to, long totalFrame) 
    {
        this.setter = setter;
        this.from = getter.getAsDouble();
        this.to = to;
        this.presentFrame = 0;
        this.totalFrame = Math.max(1, totalFrame);
        this.easing = new Easing(Easing.LINEAR);
    }
    public Animation by(Easing.EasingFunction easingFunction)
    {
        this.easing = new Easing(easingFunction);
        return this;
    }
    public void tick() 
    {
        double t = presentFrame / (double) totalFrame;
        t = Math.min(1, t);
        t = Math.max(0, t);
        setter.accept(from + (to - from) * easing.ease(t));
        if (t >= 1)
            done = true;
        else
            presentFrame ++;
    }
    public void dispose() {}
}