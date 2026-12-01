import java.util.function.DoubleConsumer;
public class BreathAnimation implements Animation
{
    private final DoubleConsumer setter; // 动画产出写进这里
    private final double min;
    private final double max;
    private final int periodFrame; // 一个呼吸周期的帧数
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
        double t = (Math.sin(2 * Math.PI * presentFrame / periodFrame) + 1) / 2; // 0..1 正弦呼吸
        setter.accept(min + (max - min) * t);
    }
    public boolean done(){return false;} // 无限循环: 摘除靠 removeAnimation, 不自删
    public void dispose(){}
}
