package framework.fx;

import framework.Animation;
import framework.Node;
import framework.Vec2;

import java.util.Objects;

/**
 * Function: 错误抖动 —— 目标节点左右高频颤抖并逐帧衰减, 播完自动归位。
 * <p>只改 {@code visualOffset}, 不影响命中区; 按帧数正弦衰减, 逐帧零分配。
 * Caller: GameScene 非法走子、LoginScene 空账号时挂到对应卡片。
 */
public final class ErrorShake extends Animation
{
    private static final int DURATION = 18;
    private static final double AMPLITUDE = 7;
    private static final double FREQUENCY = 1.9;
    private final Node target;

    public ErrorShake(Node target)
    {
        this.target = Objects.requireNonNull(target, "target");
        setEndByFrame(DURATION);
    }

    @Override
    protected void onFrame(int frameIndex)
    {
        double t = Math.min(1.0, frameIndex / (double) DURATION);
        double decay = 1 - t;
        double offset = Math.sin(frameIndex * FREQUENCY) * AMPLITUDE * decay;
        target.setVisualOffset(new Vec2(offset, 0));
    }

    @Override
    public void dispose()
    {
        target.setVisualOffset(new Vec2(0, 0));
    }

    /** Function: 给节点补播一次抖动; 已有抖动先移除, 避免两股位移互相覆盖。 */
    public static void playOn(Node target)
    {
        target.removeAnimationsOfType(ErrorShake.class);
        target.setVisualOffset(new Vec2(0, 0));
        target.addAnimation(new ErrorShake(target));
    }
}
