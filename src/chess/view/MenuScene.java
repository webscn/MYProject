package chess.view;
import chess.TableSurfaceNode;
import framework.GlassTheme;
import chess.ChessApp;
import framework.Node;
import framework.Vec2;
import framework.Scene;
import framework.UiFactory;
import framework.UiAssembly;
import framework.fx.CircleReveal;
import framework.fx.MagnetPull;
import framework.fx.MeshBlobs;
import framework.widget.Button;
import framework.widget.GlassElement;
public class MenuScene
{
    public static final String NAME = "menu";

    /** 卡片在 830x700 舞台里居中, 舞台坐标而非屏幕坐标。 */
    private static final int CARD_W = 480;
    private static final int CARD_H = 560;
    private static final int BTN_X = (CARD_W - 360) / 2;
    private static final int BTN_W = 360;
    private static final int BTN_H = 56;
    private static final int BTN_PITCH = 66;
    private static final int BTN_TOP = 138;

    private final Scene scene;
    public MenuScene(SceneManager scenes, GameScene game)
    {
        scene = new Scene(NAME);
        Node menuRoot = scene.getRoot();
        TableSurfaceNode desk = new TableSurfaceNode(ChessApp.SCREEN_W, ChessApp.SCREEN_H);
        UiAssembly.addBackdrop(menuRoot, desk);
        desk.addAnimation(new MeshBlobs());
        Node card = new Node();
        card.setSize(new Vec2(CARD_W, CARD_H));
        card.setPosition(new Vec2((ChessApp.STAGE_W - CARD_W) / 2.0, (ChessApp.STAGE_H - CARD_H) / 2.0));
        card.addElement(new GlassElement(CARD_W, CARD_H, GlassTheme.RADIUS_OUTER));
        Node stage = new Node();
        stage.setSize(new Vec2(ChessApp.STAGE_W, ChessApp.STAGE_H));
        stage.setPosition(new Vec2(ChessApp.STAGE_X, ChessApp.STAGE_Y));
        menuRoot.addChild(stage);
        stage.addChild(card);
        // createLabel 以给定 x 为文本中心, 所以标题取卡片中线而不是左边距。
        UiFactory.createLabel(card, "JAVA SWING · 中 国 象 棋", CARD_W / 2, 92, GlassTheme.KEY_HERO_SUB_TEXT);
        UiFactory.createPrimaryButton(card, "双人对战", BTN_X, BTN_TOP, BTN_W, BTN_H, 14, game::startNewGame);
        UiFactory.createPrimaryButton(card, "人机对战", BTN_X, BTN_TOP + BTN_PITCH, BTN_W, BTN_H, 14, game::startAiGame);
        Button loadBtn = UiFactory.createGlassButton(card, "读 档", BTN_X, BTN_TOP + BTN_PITCH * 2, BTN_W, BTN_H, 14,
                () -> scenes.switchTo(SaveScene.NAME, new CircleReveal(12, 14, GlassTheme.BLACK)));
        MagnetPull.attachTo(loadBtn);
        Button loginBtn = UiFactory.createGlassButton(card, "登 录", BTN_X, BTN_TOP + BTN_PITCH * 3, BTN_W, BTN_H, 14,
                () -> scenes.switchTo(LoginScene.NAME, new CircleReveal(12, 14, GlassTheme.BLACK)));
        MagnetPull.attachTo(loginBtn);
        Button netBtn = UiFactory.createGlassButton(card, "局域网联机", BTN_X, BTN_TOP + BTN_PITCH * 4, BTN_W, BTN_H, 14,
                () -> scenes.switchTo(NetLobbyScene.NAME, new CircleReveal(12, 14, GlassTheme.BLACK)));
        MagnetPull.attachTo(netBtn);
        Button exitBtn = UiFactory.createGlassButton(card, "退出游戏", BTN_X, BTN_TOP + BTN_PITCH * 5, BTN_W, 48, 12, () -> System.exit(0));
        MagnetPull.attachTo(exitBtn);
        scene.setOnEnter(() -> UiAssembly.fadeInScene(menuRoot, card));
    }
    public Scene scene()
    {
        return scene;
    }
}
