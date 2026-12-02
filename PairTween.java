import java.util.function.Supplier;
import java.util.function.Consumer;
public class PairTween implements Animation
{
    private final Consumer<Pair> setter;
    private final Pair from, to;
    private final long totalFrame;
    private long presentFrame;
    private Easing easing = new Easing(Easing.LINEAR);
    private boolean done; public boolean done(){return done; }
    public PairTween(Supplier<Pair> getter, Consumer<Pair> setter, Pair to, long totalFrame)
    {
        this.setter = setter;
        this.from = getter.get();
        this.to = to;
        this.presentFrame = 0;
        this.totalFrame = Math.max(1, totalFrame);
    }
    public Animation by(Easing.EasingFunction EasingFunction)
    {
        easing = new Easing(EasingFunction);
        return this;
    }
    public void tick()
    {
        double t = presentFrame / (double) totalFrame;
        t = Math.min(1, t);
        t = Math.max(0, t);
        setter.accept(from.add((to.sub(from)).mul(easing.ease(t))));
        if (t >= 1)
            done = true;
        else
            presentFrame++ ;
    }
    public void dispose() {}
}
