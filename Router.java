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
    //--------------------------------MouseRouter--------------------------------
    private Node.HitInfo lastHitInfo = null;
    public void routeMouseAction(MouseAction mouseAction)
    {
        MouseActionType mouseActionType = mouseAction.action();

        Node.HitInfo hitInfo = GameSystem.getInstance().getRoot().clickedNode(new Pair(mouseAction.x(), mouseAction.y()));

        if (mouseActionType == MouseActionType.LPRESS)
        {
            if (hitInfo != null)
            {
                System.out.println(hitInfo.target().getClass());
            }
            if(hitInfo == null || hitInfo.target() != keyBoardListener)
            {
                keyBoardListener = null;
                System.out.println("KeyRouter: cancle key listener");
            }
        }
        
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
    private Inputable keyBoardListener = null;
        public static void setKeyBoardListener(Inputable listener) // static method, can be called without an instance of the class
        {
            getInstance().keyBoardListener = listener;
            System.out.println("KeyRouter: setKeyBoardListener");
        }
    public void routeKeyAction(char pressedKey)
    {
        if (keyBoardListener != null)
        {
            keyBoardListener.inputKey(pressedKey);
        }
    }
}