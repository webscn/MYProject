package framework.fx;

import framework.Animation;
import framework.Node;
import framework.Vec2;

import java.util.Objects;

/**
 * Function: 漂浮元素 —— 让节点按正弦缓慢上下浮动, 永续播放。
 * <p>只改 visualOffset, 不影响命中区与阻塞排版; 相位由构造参数错开,
 * 同一屏里多个对象一起挂也不会同频摆动。
 * Caller: MenuScene 卡片里的装饰块、GameScene 顶部提示。
 */
public final class FloatElement extends Animation
{
    private static final double SPEED = 0.045;
    private final Node target;
    private final double amplitude;
    private final double phase;

    public FloatElement(Node target, double amplitude, double phase)
    {
        this.target = Objects.requireNonNull(target, "target");
        this.amplitude = amplitude;
        this.phase = phase;
    }

    @Override
    protected void onFrame(int frameIndex)
    {
        double offset = Math.sin(frameIndex * SPEED + phase) * amplitude;
        target.setVisualOffset(new Vec2(0, offset));
    }

    @Override
    public void dispose()
    {
        target.setVisualOffset(new Vec2(0, 0));
    }

    /** Function: 给节点挂漂浮, 相位按当前时刻错开, 免得多块同相。 */
    public static FloatElement decorate(Node target, double amplitude)
    {
        return new FloatElement(target, amplitude, System.nanoTime() % 1000 * 0.006);
    }
}
