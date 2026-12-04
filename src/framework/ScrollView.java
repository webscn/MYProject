package framework;

/** Function: 可滚动视口 —— 只做两件事: 把内容整体上下搬动; 把超出视口的部分裁掉。
 *  不认"行"、不认"选中"、不认任何业务回调: 谁被点中、点了算什么意思,
 *  由内容层自己按 y 坐标算, 框架不掺和。
 *  <p>Caller: 内容层的列表(棋谱 / 存档)往 content() 里塞子节点, 并调用 setContentHeight */
public class ScrollView extends Node implements WheelScrollable, Clickable
{
    private static final int SCROLL_FRAME = 8;

    private final Node contentRoot = new Node();
    private final java.util.List<java.util.function.Consumer<MouseAction>> reactions = new java.util.ArrayList<>();
    private final double scrollStep;
    private double targetOffset = 0;
    private double contentHeight = 0;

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

    /** 当前实际滚动位置(动画过程中是中间值) */
    public double getScrollOffset()
    {
        return -contentRoot.getPosition().y();
    }

    /** 内容总高度, 决定能滚多远 */
    public void setContentHeight(double height)
    {
        contentHeight = height;
        scrollTo(targetOffset);
    }

    @Override public void roll(int rotation)
    {
        if (rotation == 0)
        {
            return;
        }
        scrollTo(targetOffset + rotation * scrollStep);
    }

    public void scrollTo(double offset)
    {
        targetOffset = Math.max(0, Math.min(offset, maxOffset()));
        contentRoot.removeAnimationsOfType(VecTween.class);
        contentRoot.addAnimation(new VecTween(contentRoot::getPosition, contentRoot::setPosition,
                new Vec2(0, -targetOffset), SCROLL_FRAME).by(EasingCurve.EASE_OUT_CUBIC));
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
        contentRoot.removeAnimationsOfType(VecTween.class);
        contentRoot.setPosition(new Vec2(0, 0));
    }

    private double maxOffset()
    {
        return Math.max(0, contentHeight - getSize().y());
    }
}
