package chess.view;

import framework.Node;
import framework.InputRouter;
import framework.Scene;
import framework.fx.FadeTransition;

import java.util.HashMap;
import java.util.Map;

/** Function: 本游戏的场景注册表 + 切换动画 + 每帧 update/paint 的唯一入口。
 *  <p>这不是框架件: 框架只提供"一个根节点 + 每帧驱动", 场景怎么分、叫什么名字、
 *     谁跳到谁, 全是本游戏自己的组织方式。故放在内容侧。
 *  <p>Caller: 组装根 add 各场景并 start; 各场景按钮调 show 做跳转 */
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

    /** 首个场景直接生效, 不走过渡 */
    public void start(String name)
    {
        Scene first = scenes.get(name);
        if (first != null)
        {
            apply(first);
        }
    }

    public Scene getCurrent()
    {
        return currentScene;
    }

    public Node getRoot()
    {
        return currentScene == null ? null : currentScene.getRoot();
    }

    public Node getOverlayRoot()
    {
        return overlayRoot;
    }

    public void switchTo(String name)
    {
        switchTo(name, null);
    }

    /** 同场景重入无效, 过渡期间不重入 */
    public void switchTo(String name, FadeTransition transition)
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
