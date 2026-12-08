package chess.view;
import framework.Node;
import framework.InputRouter;
import framework.Scene;
import framework.fx.SwapTransition;
import java.util.HashMap;
import java.util.Map;
public class SceneManager
{
    private final Map<String, Scene> scenes = new HashMap<>();
    private final Node overlayRoot = new Node();
    private Scene currentScene = null;
    private boolean switching = false;
    public void register(String name, Scene scene)
    {
        scenes.put(name, scene);
    }
    public void start(String name)
    {
        Scene first = scenes.get(name);
        if (first != null)
        {
            apply(first);
        }
    }
    public Node getRoot()
    {
        return currentScene == null ? null : currentScene.getRoot();
    }
    public void switchTo(String name, SwapTransition transition)
    {
        Scene next = scenes.get(name);
        if (next == null || switching || (currentScene != null && currentScene.getName().equals(name)))
        {
            return;
        }
        switching = true;
        InputRouter.getInstance().setFocused(null);
        InputRouter.getInstance().reset();
        if (transition == null)
        {
            apply(next);
            switching = false;
            return;
        }
        overlayRoot.addAnimation(
                transition.setSwap(() -> apply(next))
                        .setOnFinish(() -> switching = false));
    }
    private void apply(Scene next)
    {
        if (currentScene != null)
        {
            currentScene.exit();
        }
        currentScene = next;
        next.enter();
    }
    public void update()
    {
        if (currentScene != null)
        {
            currentScene.getRoot().update();
        }
        overlayRoot.update();
    }
    public void paint(java.awt.Graphics2D g)
    {
        if (currentScene != null)
        {
            currentScene.getRoot().paint(g);
        }
        overlayRoot.paint(g);
    }
}
