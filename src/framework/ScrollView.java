package framework;

/** Function: 可滚动视口 —— 把内容整体上下搬动、裁掉超出部分, 并给滚轮接上缓动与惯性。
 *  不认"行"、不认"选中"、不认任何业务回调: 谁被点中、点了算什么意思,
 *  由内容层自己按 y 坐标算, 框架不掺和。
 *  <p>两层状态: targetOffset 是"要去哪"(滚轮/惯性直接改它), 每帧再把实际位置朝目标缓动过去,
 *  所以滚轮一格是滑过去的, 不会硬跳。
 *  <p>Caller: 内容层的列表(棋谱 / 存档)往 content() 里塞子节点, 并调用 setContentHeight */
public class ScrollView extends Node implements WheelScrollable, Clickable
{
    /** 每帧向目标靠近的比例, 0.25 约 0.2 秒到位 */
    private static final double APPROACH = 0.25;
    /** 惯性每帧速度衰减系数, 0.9 约 0.4 秒滑完 */
    private static final double INERTIA_FRICTION = 0.90;
    /** 滚轮估速上限 px/s, 防止一帧内多格把速度估飞 */
    private static final double INERTIA_MAX_SPEED = 2400;
    /** 低于这个速度直接停, 免得尾巴抖 */
    private static final double INERTIA_MIN_SPEED = 30;
    /** 最后一次滚轮到现在超过这么久, 才允许惯性接管 */
    private static final double INERTIA_DELAY = 0.03;

    private final Node contentRoot = new Node();
    private final java.util.List<java.util.function.Consumer<MouseAction>> reactions = new java.util.ArrayList<>();
    private final double scrollStep;
    private double targetOffset = 0;
    private double contentHeight = 0;
    private double speed = 0;
    private long lastWheelNanos = 0;

    public ScrollView(double width, double height, double scrollStep)
    {
        this.scrollStep = scrollStep;
        setSize(new Vec2(width, height));
        setClipFromElementShapes();
        addChild(contentRoot);
    }

    /** 内容容器: 直接往里 addChild */
    public Node getContent()
    {
        return contentRoot;
    }

    /** 视口自己可点: 内容层挂一个回调, 按 action 的 y 算出点到了第几行 */
    @Override
    public java.util.List<java.util.function.Consumer<MouseAction>> getReactions()
    {
        return reactions;
    }

    /** 当前实际滚动位置(缓动过程中是中间值) */
    public double getScrollOffset()
    {
        return -contentRoot.getPosition().y();
    }

    /** 内容总高度, 决定能滚多远 */
    public void setContentHeight(double height)
    {
        contentHeight = height;
        targetOffset = clampOffset(targetOffset);
        speed = 0;
        lastWheelNanos = 0;
    }

    @Override public void roll(int rotation)
    {
        if (rotation == 0)
        {
            return;
        }
        long now = System.nanoTime();
        double step = rotation * scrollStep;
        if (lastWheelNanos == 0)
        {
            // 静默后的第一格只当基准, 不估速度, 否则单击一下也会被当成全速甩
            lastWheelNanos = now;
            speed = 0;
        }
        else
        {
            double dt = Math.min(0.25, Math.max(0.008, (now - lastWheelNanos) / 1e9));
            lastWheelNanos = now;
            // 用"这一格走了多少 / 隔了多久"估速度, 再做一次低通, 免得单次事件估速太毛
            speed = clampSpeed(speed * 0.55 + (step / dt) * 0.45);
        }
        setTarget(targetOffset + step);
    }

    @Override public void update()
    {
        if (lastWheelNanos != 0)
        {
            double idle = (System.nanoTime() - lastWheelNanos) / 1e9;
            if (idle > INERTIA_DELAY)
            {
                double before = targetOffset;
                setTarget(before + speed / 60.0);
                boolean hitEdge = targetOffset == before;
                speed *= INERTIA_FRICTION;
                if (hitEdge || Math.abs(speed) < INERTIA_MIN_SPEED || maxOffset() <= 0)
                {
                    speed = 0;
                    lastWheelNanos = 0;
                }
            }
        }
        double current = getScrollOffset();
        if (Math.abs(targetOffset - current) > 0.05)
        {
            contentRoot.setPosition(new Vec2(0, -(current + (targetOffset - current) * APPROACH)));
        }
        else if (current != targetOffset)
        {
            contentRoot.setPosition(new Vec2(0, -targetOffset));
        }
        super.update();
    }

    /** 程序滚动: 目标直接给缓动层, 不自己补间 */
    public void scrollTo(double offset)
    {
        speed = 0;
        lastWheelNanos = 0;
        setTarget(offset);
    }

    /** 让 [top, bottom] 这段内容进入视口 */
    public void ensureVisible(double top, double bottom)
    {
        double viewHeight = getSize().y();
        if (top < targetOffset)
        {
            scrollTo(top);
        }
        else if (bottom > targetOffset + viewHeight)
        {
            scrollTo(bottom - viewHeight);
        }
    }

    /** 内容清空后调用, 回到顶部 */
    public void resetScroll()
    {
        contentHeight = 0;
        targetOffset = 0;
        speed = 0;
        lastWheelNanos = 0;
        contentRoot.setPosition(new Vec2(0, 0));
    }

    /** 只改目标, 实际位置在 update 里缓动过去 */
    private void setTarget(double offset)
    {
        targetOffset = clampOffset(offset);
    }

    private double clampOffset(double value)
    {
        return Math.max(0, Math.min(value, maxOffset()));
    }

    private double clampSpeed(double value)
    {
        return Math.max(-INERTIA_MAX_SPEED, Math.min(value, INERTIA_MAX_SPEED));
    }

    private double maxOffset()
    {
        return Math.max(0, contentHeight - getSize().y());
    }
}
