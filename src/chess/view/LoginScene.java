package chess.view;

import chess.TableSurfaceNode;
import chess.SaveSession;
import chess.UserStore;

import framework.DelayedAction;
import framework.EasingCurve;
import framework.GameConstants;
import framework.GlassTheme;
import chess.ChessApp;
import framework.Node;
import framework.Vec2;
import framework.VecTween;
import framework.ValueTween;
import framework.InputRouter;
import framework.Scene;
import framework.UiFactory;
import framework.UiAssembly;
import framework.fx.ErrorShake;
import framework.fx.MagnetPull;
import framework.fx.MeshBlobs;
import framework.fx.ParticleField;
import framework.fx.WipeTransition;
import framework.widget.Button;
import framework.widget.GlassElement;
import framework.widget.TextBoxNode;
import java.awt.Color;
public class LoginScene
{
    public static final String NAME = "login";

    private static final int SWAP_FRAMES = 14;
    private static final Vec2 SLOT = new Vec2(0, 0);
    private static final Vec2 BELOW = new Vec2(0, 44);
    private static final Vec2 ABOVE = new Vec2(0, -44);

    private final Scene scene;
    private final SceneManager scenes;
    private final SaveSession saves;
    private final Node loginRoot;
    private final Node card;
    private final TextBoxNode accountBox;
    private final TextBoxNode passwordBox;
    private final Button confirmButton;
    private final Button registerButton;
    private boolean registerMode;
    private boolean swapping;
    private Boolean wantRegisterMode;
    private boolean active;
    public LoginScene(SceneManager scenes, SaveSession saves)
    {
        this.scenes = scenes;
        this.saves = saves;
        scene = new Scene(NAME);
        loginRoot = scene.getRoot();
        TableSurfaceNode desk = new TableSurfaceNode(ChessApp.SCREEN_W, ChessApp.SCREEN_H);
        UiAssembly.addBackdrop(loginRoot, desk);
        desk.addAnimation(new MeshBlobs());

        card = new Node();
        card.setSize(new Vec2(400, 380));
        card.setPosition(new Vec2(215, 160));
        card.addElement(new GlassElement(400, 380, GlassTheme.RADIUS_OUTER));
        Node stage = new Node();
        stage.setSize(new Vec2(ChessApp.STAGE_W, ChessApp.STAGE_H));
        stage.setPosition(new Vec2(ChessApp.STAGE_X, ChessApp.STAGE_Y));
        loginRoot.addChild(stage);

        stage.addChild(card);
        UiFactory.createLabel(card, "登录页面", 200, 58, GlassTheme.KEY_SECTION_TITLE);
        UiFactory.createLabel(card, "账 号", 72, 104, GlassTheme.KEY_FIELD_LABEL);
        accountBox = UiAssembly.createTextBox(card, 40, 122, 320, 44);
        UiFactory.createLabel(card, "密 码", 72, 192, GlassTheme.KEY_FIELD_LABEL);
        passwordBox = UiAssembly.createTextBox(card, 40, 210, 320, 44);
        Node leftSlot = new Node();
        leftSlot.setSize(new Vec2(150, 46));
        leftSlot.setPosition(new Vec2(40, 286));
        card.addChild(leftSlot);
        confirmButton = UiFactory.createPrimaryButton(leftSlot, "登 录", 0, 0, 150, 46, 12, this::attemptLogin);
        MagnetPull.attachTo(confirmButton);
        registerButton = UiFactory.createPrimaryButton(leftSlot, "注 册", 0, 0, 150, 46, 12, this::attemptRegister);
        MagnetPull.attachTo(registerButton);
        resetMode();
        MagnetPull.attachTo(UiFactory.createGlassButton(card, "返 回", 210, 286, 150, 46, 12,
                () -> scenes.switchTo(MenuScene.NAME, new WipeTransition(GameConstants.SCENE_TRANSITION_OUT_FRAMES, GameConstants.SCENE_TRANSITION_IN_FRAMES, GlassTheme.BLACK))));
        accountBox.addInputReaction(() ->
        {
            if (active)
            {
                checkAccountPresence();
            }
        });

        scene.setOnEnter(() ->
        {
            active = true;
            resetMode();
            UiAssembly.fadeInScene(loginRoot, card);
        });
        scene.setOnExit(() -> active = false);
    }

    public Scene scene()
    {
        return scene;
    }

    /** Function: 逐键检查账号是否存在, 把"该显示哪种形态"记下来再落地;
     *  <p>打字很快时上一次飞行还没完, 直接丢结果会停在旧形态, 所以目标形态单独存一份, 飞行结束再对账。 */
    private void checkAccountPresence()
    {
        String name = accountBox.getInputText().trim();
        wantRegisterMode = name.isEmpty() ? null : !UserStore.exists(name);
        resolveMode();
    }

    /** Function: 把目标形态和当前形态对账, 不一致且没有飞行中的动画就切。 */
    private void resolveMode()
    {
        if (wantRegisterMode == null || swapping || wantRegisterMode == registerMode)
        {
            return;
        }
        if (wantRegisterMode)
        {
            switchToRegister();
        }
        else
        {
            switchToLogin();
        }
    }

    /** Function: 登录态 —— 确认按钮在槽位上, 注册按钮退到下方淡出。 */
    private void switchToLogin()
    {
        if (!registerMode || swapping)
        {
            return;
        }
        registerMode = false;
        swapping = true;
        registerButton.setHitTestEnabled(false);
        confirmButton.setHitTestEnabled(false);
        fly(registerButton, SLOT, ABOVE, 1, 0, 1, GameConstants.MODE_INACTIVE_SCALE, EasingCurve.EASE_IN_CUBIC, () -> registerButton.setVisible(false));
        fly(confirmButton, BELOW, SLOT, 0, 1, GameConstants.MODE_INACTIVE_SCALE, 1, EasingCurve.EASE_OUT_BACK, () ->
        {
            confirmButton.setHitTestEnabled(true);
            swapping = false;
            resolveMode();
        });
    }

    /** Function: 注册态 —— 确认按钮向上缩小消失, 注册按钮从下方长大归位。 */
    private void switchToRegister()
    {
        if (registerMode || swapping)
        {
            return;
        }
        registerMode = true;
        swapping = true;
        confirmButton.setHitTestEnabled(false);
        registerButton.setHitTestEnabled(false);
        fly(confirmButton, SLOT, ABOVE, 1, 0, 1, GameConstants.MODE_INACTIVE_SCALE, EasingCurve.EASE_IN_CUBIC, () -> confirmButton.setVisible(false));
        fly(registerButton, BELOW, SLOT, 0, 1, GameConstants.MODE_INACTIVE_SCALE, 1, EasingCurve.EASE_OUT_BACK, () ->
        {
            registerButton.setHitTestEnabled(true);
            swapping = false;
            resolveMode();
        });
    }

    /** Function: 一次飞行 = 位置 + 透明度 + 缩放三条轨道, 都在 SWAP_FRAMES 帧内完成。 */
    private void fly(Button button, Vec2 from, Vec2 to, double fromOpacity, double toOpacity, double fromScale,
            double toScale, EasingCurve.Curve positionCurve, Runnable onFinish)
    {
        button.setVisible(true);
        button.setAnchor(new Vec2(button.getSize().x() / 2, button.getSize().y() / 2));
        button.setPosition(from);
        button.setOpacity(fromOpacity);
        button.setVisualScaleMultiplier(fromScale);
        button.removeAnimationsOfType(VecTween.class);
        button.removeAnimationsOfType(ValueTween.class);
        VecTween move = new VecTween(button::getPosition, button::setPosition, to, SWAP_FRAMES).by(positionCurve);
        ValueTween fade = new ValueTween(button::getOpacity, button::setOpacity, toOpacity, SWAP_FRAMES);
        ValueTween grow = new ValueTween(button::getVisualScaleMultiplier, button::setVisualScaleMultiplier,
                toScale, SWAP_FRAMES);
        fade.setOnFinish(onFinish);
        button.addAnimation(move);
        button.addAnimation(fade);
        button.addAnimation(grow);
    }


    /** Function: 回到登录态并清掉所有飞行残留; 场景每次进入都调一次。 */
    private void resetMode()
    {
        registerMode = false;
        swapping = false;
        wantRegisterMode = null;

        place(confirmButton, SLOT, 1, 1);
        confirmButton.setHitTestEnabled(true);
        place(registerButton, BELOW, 0, GameConstants.MODE_INACTIVE_SCALE);
        registerButton.setHitTestEnabled(false);
    }

    private void place(Button button, Vec2 position, double opacity, double scale)
    {
        button.removeAnimationsOfType(VecTween.class);
        button.removeAnimationsOfType(ValueTween.class);
        button.setVisible(true);
        button.setAnchor(new Vec2(button.getSize().x() / 2, button.getSize().y() / 2));
        button.setPosition(position);
        button.setOpacity(opacity);
        button.setVisualScaleMultiplier(scale);
    }

    private void attemptLogin()
    {
        String account = accountBox.getInputText().trim();
        String password = passwordBox.getInputText();
        if (account.isEmpty() || password.isEmpty())
        {
            ErrorShake.playOn(card);
            InputRouter.getInstance().setFocused(account.isEmpty() ? accountBox : passwordBox);
            return;
        }
        if (!UserStore.exists(account))
        {
            wantRegisterMode = true;
            resolveMode();
            InputRouter.getInstance().setFocused(accountBox);
            return;
        }
        if (!UserStore.verify(account, password))
        {
            ErrorShake.playOn(card);
            InputRouter.getInstance().setFocused(passwordBox);
            return;
        }
        saves.setUser(UserStore.displayName(account));
        scenes.switchTo(MenuScene.NAME, new WipeTransition(GameConstants.SCENE_TRANSITION_OUT_FRAMES, GameConstants.SCENE_TRANSITION_IN_FRAMES, GlassTheme.BLACK));
    }

    private void attemptRegister()
    {
        String account = accountBox.getInputText().trim();
        String password = passwordBox.getInputText();
        if (account.isEmpty())
        {
            ErrorShake.playOn(card);
            InputRouter.getInstance().setFocused(accountBox);
            return;
        }
        if (UserStore.exists(account))
        {
            wantRegisterMode = false;
            resolveMode();
            return;
        }
        if (password.length() < GameConstants.MIN_PASSWORD_LENGTH)
        {
            ErrorShake.playOn(card);
            InputRouter.getInstance().setFocused(passwordBox);
            return;
        }
        if (!UserStore.register(account, password))
        {
            ErrorShake.playOn(card);
            return;
        }
        saves.setUser(UserStore.displayName(account));
        loginRoot.addAnimation(new DelayedAction(GameConstants.REGISTER_SUCCESS_DELAY_FRAMES,
                () -> scenes.switchTo(MenuScene.NAME, new WipeTransition(GameConstants.SCENE_TRANSITION_OUT_FRAMES, GameConstants.SCENE_TRANSITION_IN_FRAMES, GlassTheme.BLACK))));
    }
}
