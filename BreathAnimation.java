import java.util.function.DoubleConsumer;
public class BreathAnimation implements Animation
{
    private final DoubleConsumer setter;
    private final double min;
    private final double max;
    private final int periodFrame;
    private long presentFrame = 0;
    public BreathAnimation(DoubleConsumer setter, double min, double max, int periodFrame)
    {
        this.setter = setter;
        this.min = min;
        this.max = max;
        this.periodFrame = periodFrame;
    }
    public void tick()
    {
        presentFrame++;
        double t = (Math.sin(2 * Math.PI * presentFrame / periodFrame) + 1) / 2;
        setter.accept(min + (max - min) * t);
    }
    public boolean done(){return false;}
    public void dispose(){}
}
