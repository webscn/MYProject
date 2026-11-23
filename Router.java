import java.util.ArrayList;
import java.util.List;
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
    private GameSystem gameSystem = GameSystem.getInstance();
    private Node.HitInfo lastHitInfo = null;
    public void routeMouseAction(MouseAction mouseAction)
    {
        MouseActionType mouseActionType = mouseAction.action();

        Node.HitInfo hitInfo = gameSystem.getRoot().clickedNode(new Pair(mouseAction.x(), mouseAction.y()));
        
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
    private Inputable keyBoardListeners = null;
        public static void set(Inputable listener) // static method, can be called without an instance of the class
        {
            if (router == null)
                return;
            Router.router.keyBoardListeners = listener;
        }
        public static void removeKeyBoardListener()
        {
            if (router == null)
                return;
            Router.router.keyBoardListeners = null;
        }
    public void routeKeyAction(char pressedKey)
    {
        if (keyBoardListeners != null)
        {
            keyBoardListeners.inputKey(pressedKey);
        }
    }
}