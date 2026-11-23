public class MouseRouter 
{
    private static MouseRouter mouseRouter = null;
    private MouseRouter()
    {
    }
    public static MouseRouter getInstance()
    {
        if (mouseRouter != null)
        {
            return mouseRouter;
        }
        mouseRouter = new MouseRouter();
        return mouseRouter;
    }
    
    private Clickable hovered = null;   // 成员字段, 跨调用保持
    public void RouteMouseAction(MouseAction mouseAction)
    {
        MouseActionType mouseActionType = mouseAction.action();
        Node.HitInfo hitInfo = GameSystem.getInstance().getRoot()
            .clickedNode(new Pair(mouseAction.x(), mouseAction.y()));
        Clickable presentHovered = hitInfo == null ? null : hitInfo.target();

        // 移动: 把命中变化翻译成 ENTER / EXIT, 各发给正确的对象
        if (mouseActionType == MouseActionType.NONE)
        {
            if (presentHovered == hovered) return;
            if (hovered != null)
                hovered.applyReaction(new MouseAction(MouseActionType.EXIT, mouseAction.position()));
            if (presentHovered != null)
                presentHovered.applyReaction(new MouseAction(MouseActionType.ENTER, mouseAction.position()));
            hovered = presentHovered;          // ← 你漏掉的关键行
            return;
        }

        // 点击类事件: 发给当前命中节点, 点空白安全忽略
        if (hitInfo == null) return;
        hitInfo.target().applyReaction(new MouseAction(mouseActionType, mouseAction.position()));
    }

}