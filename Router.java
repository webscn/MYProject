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
    //--------------------------------Ovrral--------------------------------
    private Node focusedNode = null;
    //--------------------------------MouseRouter--------------------------------
    private Node.HitInfo lastHitInfo = null;
    public void routeMouseAction(MouseAction mouseAction)
    {
        MouseActionType mouseActionType = mouseAction.action();

        Node.HitInfo hitInfo = GameSystem.getInstance().getRoot().clickedNode(new Pair(mouseAction.x(), mouseAction.y()));

        checkKeyListener(hitInfo, mouseActionType);//检查键盘事件的焦点
        
        if (mouseActionType == MouseActionType.NONE)
        {
            if (lastHitInfo == null)
            {
                if (hitInfo != null)
                {
                    hitInfo.target().applyReaction(new MouseAction (MouseActionType.ENTER, hitInfo.point ()));
                }
            }
            else if (hitInfo == null)
            {
                lastHitInfo.target().applyReaction(new MouseAction (MouseActionType.EXIT, lastHitInfo.point ()));
            }
            else if (hitInfo.target() != lastHitInfo.target())
            {
                lastHitInfo.target().applyReaction(new MouseAction (MouseActionType.EXIT, lastHitInfo.point ()));
                hitInfo.    target().applyReaction(new MouseAction (MouseActionType.ENTER, hitInfo.point ()   ));
            }
        }
        else if (hitInfo != null)
        {
            hitInfo.target().applyReaction(new MouseAction(mouseActionType, hitInfo.point()));
        }
        lastHitInfo = hitInfo;
        return;
    }
    //--------------------------------KeyRouter--------------------------------
    private void checkKeyListener(Node.HitInfo hitInfo, MouseActionType mouseActionType)
    {
        if (mouseActionType != MouseActionType.LPRESS)
        {
            return;
        }
        Inputable presentInputable = null;
        if (hitInfo != null && hitInfo.target() instanceof Inputable inputable)
        {
            presentInputable = inputable;
        }
        Inputable focusedInputable = focusedNode instanceof Inputable input ? input : null; // 没聚焦时为 null, 不拦截
        if (presentInputable != focusedInputable) // 两边都可能为 null，同引用跳过
        {
            if (focusedInputable != null)
            {
                focusedInputable.detachFromRouter();
            }
            if (presentInputable != null)
            {
                presentInputable.attachToRouter();
            }
        }
    }
        public static void setKeyBoardListener(Node listener) // static method, can be called without an instance of the class
        {
            if (listener != null && !(listener instanceof Inputable)) // null=清焦是合法操作, 只拦非 Inputable
                return;
            getInstance().focusedNode = listener;
            if (listener != null)
            {
                System.out.println("KeyRouter: setKeyBoardListener");
            }
            return;
        }
    public void routeKeyAction(char pressedKey)
    {
        if (!(focusedNode instanceof Inputable focusedInputable))
            return;
        focusedInputable.inputKey(pressedKey);
    }
}