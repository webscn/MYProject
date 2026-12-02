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

    public void reset()
    {
        Map<Clickable, Pair> leaving = new LinkedHashMap<>(hoveredTargets);
        if (pressedNode != null)
        {
            leaving.putIfAbsent(pressedNode, lastHitInfo != null ? lastHitInfo.point() : new Pair(0, 0));
        }
        for (Map.Entry<Clickable, Pair> entry : leaving.entrySet())
        {
            entry.getKey().applyReaction(new MouseAction(MouseActionType.EXIT, entry.getValue()));
        }
        focusedNode = null;
        pressedNode = null;
        lastHitInfo = null;
        hoveredTargets.clear();
        lastClickTarget = null;
        lastClickTime = 0;
        return;
    }

    private Focusable focusedNode = null;
        public void setFocused(Focusable focusable)
        {
            if (focusable == focusedNode)
                return;
            if (focusable == null && focusedNode == null)
                return;
            focusedNode = focusable;
            notifyFocus(focusable);
            return;
        }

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

    private Node.HitInfo lastHitInfo = null;
    private Clickable pressedNode = null;
    private final Map<Clickable, Pair> hoveredTargets = new LinkedHashMap<>();
    private static final long DOUBLE_CLICK_MS = 320;
    private Clickable lastClickTarget = null;
    private long lastClickTime = 0;

    public void routeMouseAction(MouseAction mouseAction)
    {
        MouseActionType type = mouseAction.action();
        List<Node.HitInfo> chain = GameSystem.getInstance().getRoot()
                .hitChain(new Pair(mouseAction.x(), mouseAction.y()));

        if (type == MouseActionType.SCROLL)
        {
            Node.HitInfo roll = topInfo(chain, Rollable.class);
            if (roll != null)
            {
                ((Rollable) roll.target()).roll(mouseAction.amount());
            }
            return;
        }

        Node.HitInfo hit = topInfo(chain, Clickable.class);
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
                    releasePressed(hit.point());
                pressedNode = target;
                target.applyReaction(new MouseAction(MouseActionType.LPRESS, hit.point()));
                break;

            case LRELEASE:

                if (pressedNode != null)
                {
                    Clickable released = pressedNode;
                    pressedNode = null;
                    Pair p = hit != null ? hit.point()
                            : lastHitInfo != null ? lastHitInfo.point()
                            : new Pair(mouseAction.x(), mouseAction.y());
                    released.applyReaction(new MouseAction(MouseActionType.LRELEASE, p));
                    released.applyReaction(new MouseAction(MouseActionType.CLICK, p));
                    long now = System.currentTimeMillis();
                    if (released == lastClickTarget && now - lastClickTime <= DOUBLE_CLICK_MS)
                    {
                        lastClickTarget = null;
                        lastClickTime = 0;
                        released.applyReaction(new MouseAction(MouseActionType.DOUBLE_CLICK, p));
                    }
                    else
                    {
                        lastClickTarget = released;
                        lastClickTime = now;
                    }
                }
                break;

            default:
                if (target != null)
                    target.applyReaction(new MouseAction(type, hit.point()));
        }
        lastHitInfo = hit;
    }

    private void exitDropped(List<Node.HitInfo> chain)
    {
        Map<Clickable, Pair> current = new LinkedHashMap<>();
        for (Node.HitInfo info : chain)
        {
            if (info.target() instanceof Clickable clickable)
            {
                current.put(clickable, info.point());
            }
        }
        for (Map.Entry<Clickable, Pair> entry : hoveredTargets.entrySet())
        {
            if (current.containsKey(entry.getKey()))
                continue;
            entry.getKey().applyReaction(new MouseAction(MouseActionType.EXIT, entry.getValue()));
            if (pressedNode == entry.getKey())
                releasePressed(entry.getValue());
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
                clickable.applyReaction(new MouseAction(MouseActionType.NONE, info.point()));
        }
    }

    private static Node.HitInfo topInfo(List<Node.HitInfo> chain, Class<?> type)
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

    private void releasePressed(Pair point)
    {
        pressedNode.applyReaction(new MouseAction(MouseActionType.LRELEASE, point));
        pressedNode = null;
    }

        public void routeKeyAction(char pressedKey)
        {
            if (!(focusedNode instanceof Inputable focusedInputable))
                return;
            focusedInputable.inputKey(pressedKey);
        }
}
