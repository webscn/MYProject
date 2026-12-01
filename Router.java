import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
public class Router
{
    private static Router router = null;
    private Router()
    {
    }
    public static Router getInstance()
    {
        if (router != null)
        {
            return router;
        }
        router = new Router();
        return router;
    }
    //--------------------------------lifecycle management--------------------------------
    public void reset()
    {
        Map<Clickable, Pair> leaving = new LinkedHashMap<>(hoveredTargets); // 快照: 反应链里可能再进 Router
        if (pressedNode != null) // 按压中的节点: 可能已不在链上(按下后挪走), 也要补
        {
            leaving.putIfAbsent(pressedNode, lastHitInfo != null ? lastHitInfo.point() : new Pair(0, 0));
        }
        for (Map.Entry<Clickable, Pair> entry : leaving.entrySet()) // 补发离场: 悬停色/缩放/棋盘鼠标点都要收尾
        {
            entry.getKey().applyReaction(new MouseAction(MouseActionType.EXIT, entry.getValue())); // 只发 EXIT, 不发 LRELEASE: 后者会让按钮动作二次触发
        }
        focusedNode = null; // 不在这摘旧: sceenChanger 先 setFocused(null) 走回调
        pressedNode = null;
        lastHitInfo = null;
        hoveredTargets.clear(); // 场景换了: 上一帧的链没有意义
        return;
    }
    //--------------------------------Ovrral--------------------------------
    private Focusable focusedNode = null;
        public void setFocused(Focusable focusable)
        {
            if (focusable == focusedNode) // 同一个目标重复点: 不动
                return;
            if (focusable == null && focusedNode == null)
                return;
            focusedNode = focusable;
            notifyFocus(focusable); // 摘旧挂新(换色/提示点)全在 GameSystem 的回调里做
            return;
        }
    //--------------------------------focus reaction--------------------------------
    private final List<Consumer<Focusable>> focusReactions = new ArrayList<>();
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
    //--------------------------------MouseRouter--------------------------------
    private Node.HitInfo lastHitInfo = null;
    private Clickable pressedNode = null;
    private final Map<Clickable, Pair> hoveredTargets = new LinkedHashMap<>(); // 上一帧的链: clickable → 它当时收到的点

    public void routeMouseAction(MouseAction mouseAction)
    {
        MouseActionType type = mouseAction.action();
        List<Node.HitInfo> chain = GameSystem.getInstance().getRoot()
                .clickedChain(new Pair(mouseAction.x(), mouseAction.y()));
        Node.HitInfo hit = chain.isEmpty() ? null : chain.get(chain.size() - 1); // 末端=最上层=真正目标
        Clickable target = hit == null ? null : hit.target();
        exitDropped(chain); // 和上一帧的链比对: 掉出去的 clickable 都收 EXIT(含垫在下面的棋盘)
        dispatchSideEvents(chain); // 链上非末端节点一律 NONE: 它们只要鼠标位置

        switch (type)
        {
            case NONE:
                // 悬停: 目标变了先 ENTER 新的(旧的已在 exitDropped 里收 EXIT); 目标没变也派发 NONE
                boolean same = hit != null && lastHitInfo != null
                        && hit.target() == lastHitInfo.target();
                if (!same)
                {
                    if (target != null)
                        target.applyReaction(new MouseAction(MouseActionType.ENTER, hit.point()));
                }
                else
                {
                    target.applyReaction(new MouseAction(MouseActionType.NONE, hit.point()));
                }
                break;

            case LPRESS:
                if (target == null)
                    break;
                if (pressedNode != null && pressedNode != target)
                    releasePressed(hit.point()); // 旧捕获悬空: 补发释放
                pressedNode = target; // 捕获: 记下谁被按下
                target.applyReaction(new MouseAction(MouseActionType.LPRESS, hit.point()));
                break;

            case LRELEASE:
                // 释放只属于按下的节点, 不看当前命中的节点
                // 能走到这里的 LRELEASE 必然是"按下后没掉出链"(掉出链时 exitDropped 已补发释放并清捕获)
                // 故先发 LRELEASE 让外观收尾, 再补发 CLICK 表示"点中了": 业务动作只挂 CLICK
                if (pressedNode != null)
                {
                    Clickable released = pressedNode;
                    pressedNode = null; // 先解除捕获: 反应链里可能切场景触发 Router.reset
                    Pair p = hit != null ? hit.point()
                            : lastHitInfo != null ? lastHitInfo.point()
                            : new Pair(mouseAction.x(), mouseAction.y());
                    released.applyReaction(new MouseAction(MouseActionType.LRELEASE, p));
                    released.applyReaction(new MouseAction(MouseActionType.CLICK, p));
                }
                break;

            default:
                if (target != null)
                    target.applyReaction(new MouseAction(type, hit.point()));
        }
        lastHitInfo = hit;
    }

    /** Function: 上一帧在链上、这一帧掉出去的 clickable 补发 EXIT
     *  用"链快照"判断离场: 被别的节点盖住但仍在链上的(如下层棋盘)不算离开, 继续收 NONE
     *  <p>Caller: routeMouseAction */
    private void exitDropped(List<Node.HitInfo> chain)
    {
        Map<Clickable, Pair> current = new LinkedHashMap<>();
        for (Node.HitInfo info : chain)
        {
            current.put(info.target(), info.point());
        }
        for (Map.Entry<Clickable, Pair> entry : hoveredTargets.entrySet())
        {
            if (current.containsKey(entry.getKey()))
                continue;
            entry.getKey().applyReaction(new MouseAction(MouseActionType.EXIT, entry.getValue()));
            if (pressedNode == entry.getKey()) // 按住时鼠标离开(或按钮挪走): 补发 LRELEASE 当松开
                releasePressed(entry.getValue());
        }
        hoveredTargets.clear();
        hoveredTargets.putAll(current);
    }
    /** Function: 链上非末端节点收 NONE: 垫在下面的节点只要鼠标位置, 不参与真实事件
     *  <p>Caller: routeMouseAction */
    private void dispatchSideEvents(List<Node.HitInfo> chain)
    {
        for (int i = 0; i < chain.size() - 1; i++)
        {
            Node.HitInfo info = chain.get(i);
            info.target().applyReaction(new MouseAction(MouseActionType.NONE, info.point()));
        }
    }

    private void releasePressed(Pair point)
    {
        pressedNode.applyReaction(new MouseAction(MouseActionType.LRELEASE, point));
        pressedNode = null;
    }
    //--------------------------------KeyRouter--------------------------------
        public void routeKeyAction(char pressedKey)
        {
            if (!(focusedNode instanceof Inputable focusedInputable))
                return;
            focusedInputable.inputKey(pressedKey);
        }
}