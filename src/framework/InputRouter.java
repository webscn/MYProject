package framework;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
public class InputRouter
{
    /** Function: 焦点调试开关 —— 加 -Dfocus.debug 启动时只求值一次, 平时零开销。 */
    private static final boolean DEBUG_FOCUS = Boolean.getBoolean("focus.debug");

    private static InputRouter router = null;
    private InputRouter()
    {
    }
    public static InputRouter getInstance()
    {
        if (router != null)
        {
            return router;
        }
        router = new InputRouter();
        return router;
    }

    /** Function: 整体复位（切场景时调用）—— 归还悬停与按压、清焦点与双击账本。 */
    public void reset()
    {
        clearHover();
        /* 焦点账本清空的同时必须通知旧持有者, 否则"账本上已无焦点、控件里还亮着"
         * 的状态会残留在场景之外。 */
        Focusable previous = focusedNode;
        focusedNode = null;
        if (previous != null)
            previous.setUnfocused();
        lastClickTarget = null;
        lastClickTime = 0;
        lastClickPoint = null;
    }

    /** Function: 把当前悬停项与按压账本一次性归还。
     *  <p>指针离开组件时 AWT 不再产生移动事件, 靠 {@link #routeMouseAction} 的差分
     *  永远不会触发 EXIT, 控件会停在悬停态。{@code MouseTracker.mouseExited} 调这里兜底。 */
    public void clearHover()
    {
        for (Map.Entry<Clickable, Node.HitInfo> entry : hoveredTargets.entrySet())
        {
            if (pressedNode == entry.getKey())
                pressedNode = null;
            entry.getKey().handleMouseAction(new MouseAction(MouseActionType.EXIT,
                    entry.getValue().worldPoint(), entry.getValue().localPoint()));
        }
        hoveredTargets.clear();
        pressedNode = null;
        lastHitInfo = null;
    }

    private Focusable focusedNode = null;

    /** 设置焦点；传 null 即失焦。焦点是全局唯一的，同一时刻最多一个节点持有。
     *  <p>失焦时机：由 {@link #routeMouseAction} 统一处理——一次按下若没有落在
     *  当前焦点节点（含其子树）上，焦点立即归还；具体组件只在"自己应该拿到焦点"
     *  时调用本方法，不需要自己判断什么时候该清。 */
        public void setFocused(Focusable focusable)
        {
            if (focusable == focusedNode)
                return;
            Focusable previous = focusedNode;
            focusedNode = focusable;

            /* 先让旧持有者自己失焦。这一步由 InputRouter 直接完成、不经过订阅者：
             * 账本清了，节点内部的状态位必须同时清，否则没人订阅时就会留下"账本
             * 上已无焦点、外观却还亮着"的节点。 */
            if (previous != null)
            {
                previous.setUnfocused();
            }
            notifyFocus(focusable);
        }

    private final List<Consumer<Focusable>> focusReactions = new ArrayList<>();

    /** 注册焦点监听。每次焦点真正变化都会回调一次，参数是新的持有者。
     *  <p>参数为 null 表示"当前没有任何节点持有焦点"（失焦），订阅者据此撤销表现层
     *  的东西（高亮框、落点提示等）。节点的内部状态位已经由 {@link #setFocused} 直接
     *  改过，订阅者不需要也不应该再去改它。
     *  <p>注意：注册是永久的，没有对应的移除方法；同一个订阅者不要重复注册。 */
        public void addFocusReaction(Consumer<Focusable> reaction)
        {
            focusReactions.add(reaction);
        }
        private void notifyFocus(Focusable focusable)
        {
            for (Consumer<Focusable> reaction : focusReactions)
            {
                reaction.accept(focusable);
            }
        }

    private Node.HitInfo lastHitInfo = null;
    private Clickable pressedNode = null;
    private final Map<Clickable, Node.HitInfo> hoveredTargets = new LinkedHashMap<>();
    private static final long DOUBLE_CLICK_MS = 320;
    /** Function: 两次点击允许的最大指针位移(世界坐标像素)。超出即视为两次独立单击。 */
    private static final double DOUBLE_CLICK_MAX_DRIFT = 8;
    private Clickable lastClickTarget = null;
    private long lastClickTime = 0;
    private Vec2 lastClickPoint = null;

    /**
     * Function: 两次点击的指针位移是否仍在双击容差内。
     * 没有上一次点击记录时返回 true —— 首次点击的重置逻辑由时间与目标判定负责。
     * @param world 第二次点击的世界坐标
     */
    private boolean isWithinDoubleClickDrift(Vec2 world)
    {
        if (lastClickPoint == null)
        {
            return true;
        }
        return Math.hypot(world.x() - lastClickPoint.x(), world.y() - lastClickPoint.y()) <= DOUBLE_CLICK_MAX_DRIFT;
    }

    public void routeMouseAction(MouseAction mouseAction)
    {
        MouseActionType type = mouseAction.action();
        Node root = AppBinding.getRoot();
        if (root == null)
        {
            return;
        }
        List<Node.HitInfo> chain = root.hitTestChainAtWorldPoint(new Vec2(mouseAction.x(), mouseAction.y()));

        if (type == MouseActionType.SCROLL)
        {
            Node.HitInfo roll = hitTargetOfType(chain, WheelScrollable.class);
            if (roll != null)
            {
                ((WheelScrollable) roll.target()).roll(mouseAction.amount());
            }
            return;
        }

        Node.HitInfo hit = hitTargetOfType(chain, Clickable.class);
        Clickable target = hit == null ? null : (Clickable) hit.target();
        exitDropped(chain);
        dispatchSideEvents(chain, hit);

        switch (type)
        {
            case NONE:

                boolean same = hit != null && lastHitInfo != null
                        && hit.target() == lastHitInfo.target();
                if (!same)
                {
                    if (target != null)
                        target.handleMouseAction(new MouseAction(MouseActionType.ENTER, hit.worldPoint(), hit.localPoint()));
                }
                else
                {
                    target.handleMouseAction(new MouseAction(MouseActionType.NONE, hit.worldPoint(), hit.localPoint()));
                }
                break;

            case LEFT_PRESS:

                if (DEBUG_FOCUS)
                {
                    StringBuilder sb = new StringBuilder("[focus] point=(").append(mouseAction.x()).append(",").append(mouseAction.y()).append(") chain=[");
                    for (Node.HitInfo info : chain)
                    {
                        sb.append(info.target().getClass().getSimpleName()).append(" ");
                    }
                    sb.append("] focused=").append(focusedNode == null ? "null" : focusedNode.getClass().getSimpleName())
                            .append(" contains=").append(chainContainsFocus(chain));
                    System.out.println(sb);
                }

                /* 一次按下只保留一个焦点：点到的不是当前焦点节点（点空白、点别的
                 * 可点击元素、点到被焦点节点之外的地方），焦点当场归还。
                 * 规则统一放这里，调用方不必再逐个手写 setFocused(null)。 */
                if (!chainContainsFocus(chain))
                    setFocused(null);

                if (target == null)
                    break;
                if (pressedNode != null && pressedNode != target)
                    releasePressed(hit);
                pressedNode = target;
                target.handleMouseAction(new MouseAction(MouseActionType.LEFT_PRESS, hit.worldPoint(), hit.localPoint()));
                break;

            case LEFT_RELEASE:

                if (pressedNode != null)
                {
                    Clickable released = pressedNode;
                    pressedNode = null;
                    Node.HitInfo info = hit != null ? hit : lastHitInfo;
                    Vec2 world = info != null ? info.worldPoint() : new Vec2(mouseAction.x(), mouseAction.y());
                    Vec2 local = info != null ? info.localPoint() : world;
                    released.handleMouseAction(new MouseAction(MouseActionType.LEFT_RELEASE, world, local));
                    released.handleMouseAction(new MouseAction(MouseActionType.CLICK, world, local));
                    long now = System.currentTimeMillis();
                    if (released == lastClickTarget
                            && now - lastClickTime <= DOUBLE_CLICK_MS
                            && isWithinDoubleClickDrift(world))
                    {
                        lastClickTarget = null;
                        lastClickTime = 0;
                        lastClickPoint = null;
                        released.handleMouseAction(new MouseAction(MouseActionType.DOUBLE_CLICK, world, local));
                    }
                    else
                    {
                        lastClickTarget = released;
                        lastClickTime = now;
                        lastClickPoint = world;
                    }
                }
                break;

            default:
                if (target != null)
                    target.handleMouseAction(new MouseAction(type, hit.worldPoint(), hit.localPoint()));
        }
        lastHitInfo = hit;
    }

    /** 命中链里是否包含当前焦点节点（含其子树）。
     *  <p>焦点节点自己是链上的一环，所以"点它或点它内部的子节点"都算命中；
     *  点在它外面则链里没有它。没有焦点时视为"无需归还"，返回 true。 */
    private boolean chainContainsFocus(List<Node.HitInfo> chain)
    {
        if (focusedNode == null)
            return true;
        for (Node.HitInfo info : chain)
        {
            if (info.target() == focusedNode)
                return true;
        }
        return false;
    }

    private void exitDropped(List<Node.HitInfo> chain)
    {
        Map<Clickable, Node.HitInfo> current = new LinkedHashMap<>();
        for (Node.HitInfo info : chain)
        {
            if (info.target() instanceof Clickable clickable)
            {
                current.put(clickable, info);
            }
        }
        for (Map.Entry<Clickable, Node.HitInfo> entry : hoveredTargets.entrySet())
        {
            if (current.containsKey(entry.getKey()))
                continue;
            Node.HitInfo gone = entry.getValue();
            /* 指针离开 = 这次的按压作废: 只清账本, 不发 LEFT_RELEASE。
             * 否则"按下后拖出、在外面松手"会被当成一次正常释放, 触发业务反应。 */
            if (pressedNode == entry.getKey())
                pressedNode = null;
            entry.getKey().handleMouseAction(new MouseAction(MouseActionType.EXIT, gone.worldPoint(), gone.localPoint()));
        }
        hoveredTargets.clear();
        hoveredTargets.putAll(current);
    }

    private void dispatchSideEvents(List<Node.HitInfo> chain, Node.HitInfo hit)
    {
        for (Node.HitInfo info : chain)
        {
            if (info == hit)
                break;
            if (info.target() instanceof Clickable clickable)
                clickable.handleMouseAction(new MouseAction(MouseActionType.NONE, info.worldPoint(), info.localPoint()));
        }
    }

    private static Node.HitInfo hitTargetOfType(List<Node.HitInfo> chain, Class<?> type)
    {
        for (int i = chain.size() - 1; i >= 0; i--)
        {
            if (type.isInstance(chain.get(i).target()))
            {
                return chain.get(i);
            }
        }
        return null;
    }

    private void releasePressed(Node.HitInfo info)
    {
        pressedNode.handleMouseAction(new MouseAction(MouseActionType.LEFT_RELEASE, info.worldPoint(), info.localPoint()));
        pressedNode = null;
    }

        public void routeKeyAction(char pressedKey)
        {
            if (!(focusedNode instanceof KeyInputable focusedInputable))
                return;
            focusedInputable.handleKeyInput(pressedKey);
        }
}
