package chess.view;

import chess.TableSurfaceNode;

import framework.Node;
import framework.Vec2;
import framework.Scene;
import framework.UiFactory;
import framework.UiAssembly;
import framework.fx.FadeTransition;
import framework.fx.ParticleField;
import framework.widget.ShapeElement;

/** Function: 主菜单场景 —— 五个入口按钮。
 *  <p>Caller: GameRuntime 组装时 new 一次并注册到 SceneManager */
public class MenuScene
{
    public static final String NAME = "menu";

    private final Scene scene;

    public MenuScene(SceneManager scenes, GameScene game)
    {
        scene = new Scene(NAME);
        Node menuRoot = scene.getRoot();
        UiAssembly.addBackdrop(menuRoot, new TableSurfaceNode(830, 700));
        menuRoot.addChild(newParticleLayer());

        Node card = new Node();
        card.setSize(new Vec2(420, 470));
        card.setPosition(new Vec2(205, 115));
        card.addElement(new ShapeElement(UiFactory.createRoundedRect(420, 470), 21));
        UiAssembly.addRoundedCardBorder(card, 420, 470);
        menuRoot.addChild(card);

        UiFactory.createLabel(card, "中 国 象 棋", 210, 50, 16);
        UiFactory.createButton(card, "双人对战", 60, 106, 300, 48, game::startNewGame);
        UiFactory.createButton(card, "人机对战", 60, 176, 300, 48, game::startAiGame);
        UiFactory.createButton(card, "读 档", 60, 246, 300, 48, () -> scenes.switchTo(SaveScene.NAME, new FadeTransition(12, 2, 12)));
        UiFactory.createButton(card, "登 录", 60, 316, 300, 48, () -> scenes.switchTo(LoginScene.NAME, new FadeTransition(12, 2, 12)));
        UiFactory.createButton(card, "退出游戏", 60, 386, 300, 48, () -> System.exit(0));
        scene.setOnEnter(() -> UiAssembly.fadeInScene(menuRoot, card));
    }

    public Scene scene()
    {
        return scene;
    }

    /** Function: 造一层透明粒子节点 —— 铺在背景桌面之上、内容卡片之下, 不参与命中测试。 */
    private static Node newParticleLayer()
    {
        Node layer = new Node();
        layer.setSize(new Vec2(830, 700));
        layer.setHitTestEnabled(false);
        layer.addAnimation(new ParticleField(830, 700, 140));
        return layer;
    }
}
