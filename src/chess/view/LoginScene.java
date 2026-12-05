package chess.view;

import chess.TableSurfaceNode;
import chess.SaveSession;

import framework.Node;
import framework.Vec2;
import framework.InputRouter;
import framework.Scene;
import framework.UiFactory;
import framework.UiAssembly;
import framework.fx.FadeTransition;
import framework.fx.ParticleField;
import framework.widget.ShapeElement;
import framework.widget.TextBoxNode;

import java.awt.Rectangle;

/** Function: 登录场景 —— 账号/密码输入, 结果写进 SaveSession 的当前用户。
 *  <p>Caller: GameRuntime 组装时 new 一次并注册到 SceneManager */
public class LoginScene
{
    public static final String NAME = "login";

    private final Scene scene;

    public LoginScene(SceneManager scenes, SaveSession saves)
    {
        scene = new Scene(NAME);
        Node loginRoot = scene.getRoot();
        UiAssembly.addBackdrop(loginRoot, new TableSurfaceNode(830, 700));
        loginRoot.addChild(newParticleLayer());

        Node card = new Node();
        card.setSize(new Vec2(400, 380));
        card.setPosition(new Vec2(215, 150));
        card.addElement(new ShapeElement(new Rectangle(0, 0, 400, 380), 21));
        UiAssembly.addCardBorder(card, 400, 380);
        loginRoot.addChild(card);

        UiFactory.createLabel(card, "登 录", 200, 60, 16);
        UiFactory.createLabel(card, "账号", 72, 110, 10);
        TextBoxNode accountBox = UiAssembly.createTextBox(card, 40, 124, 320, 40);
        UiFactory.createLabel(card, "密码", 72, 204, 10);
        TextBoxNode passwordBox = UiAssembly.createTextBox(card, 40, 218, 320, 40);
        UiFactory.createButton(card, "确 认", 40, 286, 140, 44, () ->
        {
            String account = accountBox.getInputText().trim();
            if (account.isEmpty() || passwordBox.getInputText().isEmpty())
            {
                InputRouter.getInstance().setFocused(accountBox);
                return;
            }
            saves.setUser(account);
            scenes.switchTo(MenuScene.NAME, new FadeTransition(12, 2, 12));
        });
        UiFactory.createButton(card, "返 回", 220, 286, 140, 44, () -> scenes.switchTo(MenuScene.NAME, new FadeTransition(12, 2, 12)));
        scene.setOnEnter(() -> UiAssembly.fadeInScene(loginRoot, card));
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
