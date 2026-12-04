package framework;

import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Function: 顺序播放一串动画——当前一步播完的同一帧立刻开始下一步, 中间没有空档。
 *
 * 用法:
 * <pre>
 * node.addAnimation("eating", new SequentialAnimation(
 *         new VecTween(...),            // 先飞过去
 *         new ValueTween(...)                 // 再回正
 * ).setOnFinish(() -> SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CAPTURE)));
 * </pre>
 *
 * 与「在 onFinish 里 addAnimation 下一个」的区别: 后者要等下一帧才启动, 视觉上会卡一拍;
 * 本类在 {@link #onFrame(int)} 里用 while 循环推进, 前一步结束当帧就调后一步的第一帧。
 *
 * 注意:
 * <ul>
 *   <li>某一步若为永续动画(两个结束条件都不设), 整条链会停在那一步; 需要收尾时给链本身
 *       {@link #setEndWhen} 或 {@link #setEndByFrame}。</li>
 *   <li>链自己的帧号是"链执行了多少帧", 不等于各步帧数之和。</li>
 *   <li>{@link #dispose()} 会释放所有步, 包括还没轮到播放的。</li>
 * </ul>
 */
public final class SequentialAnimation extends OverlayAnimation
{
    private final List<Animation> steps;
    private int currentStepIndex;

    /** Function: 用可变参数构造; 步骤不能为空, 也不能含 null。 */
    public SequentialAnimation(Animation... steps)
    {
        this(Arrays.asList(steps));
    }

    /** Function: 用列表构造; 会做防御式拷贝, 外部后续修改不影响本对象。 */
    public SequentialAnimation(List<Animation> steps)
    {
        Objects.requireNonNull(steps, "steps");
        if (steps.isEmpty()) throw new IllegalArgumentException("steps 不能为空");
        this.steps = new ArrayList<>(steps);
        for (int i = 0; i < this.steps.size(); i++)
            Objects.requireNonNull(this.steps.get(i), "steps[" + i + "]");
    }
    /** Function: 步骤总数。 */
    public int getStepCount()
    {
        return steps.size();
    }
    /** Function: 正在播放的步骤下标; 全部播完时等于步骤总数。 */
    public int getCurrentStepIndex()
    {
        return currentStepIndex;
    }
    @Override
    protected void onFrame(int chainFrame)
    {
        while (currentStepIndex < steps.size())
        {
            Animation current = steps.get(currentStepIndex);
            current.advance();
            if (!current.done()) return;
            currentStepIndex++;
        }
        markDone();
    }

    /** Function: 只画当前步的叠加层, 已播完的步不再画; 当前步不是叠加层动画时跳过。 */
    @Override
    public void overlay(Graphics2D g)
    {
        if (currentStepIndex >= steps.size()) return;
        Animation current = steps.get(currentStepIndex);
        if (current instanceof OverlayAnimation)
            ((OverlayAnimation) current).overlay(g);
    }

    @Override
    public void dispose()
    {
        for (Animation step : steps)
            step.dispose();
    }
}
