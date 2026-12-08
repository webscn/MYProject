package chess;

import chess.view.GameScene;
import chess.view.LoginScene;
import chess.view.MenuScene;
import chess.view.NetLobbyScene;
import chess.view.SaveScene;
import chess.view.SceneManager;

import framework.AppBinding;
import framework.Node;
import framework.SoundPlayer;

import java.awt.Graphics2D;

/** Function: 组装根 —— 建四个场景、把它们交给 SceneManager、把根节点交还给框架;
 *           不含任何业务逻辑, 也不做任何绘制。
 *  <p>Caller: main */
public class GameRuntime implements AppBinding.RootProvider
{
    private static GameRuntime gameSystem = null;

    private final SceneManager scenes = new SceneManager();
    private final SaveSession saves = new SaveSession();

    private GameRuntime()
    {
        SoundPlayer.getInstance().warmUp();
        AppBinding.install(this);

        GameScene game = new GameScene(scenes, saves);
        MenuScene menu = new MenuScene(scenes, game);
        LoginScene login = new LoginScene(scenes, saves);
        SaveScene save = new SaveScene(scenes, saves, game);
        NetLobbyScene netLobby = new NetLobbyScene(scenes, game, saves);

        scenes.register(GameScene.NAME, game.scene());
        scenes.register(MenuScene.NAME, menu.scene());
        scenes.register(LoginScene.NAME, login.scene());
        scenes.register(SaveScene.NAME, save.scene());
        scenes.register(NetLobbyScene.NAME, netLobby.scene());
        scenes.start(MenuScene.NAME);
    }

    public static GameRuntime getInstance()
    {
        return gameSystem;
    }

    public static void initialize()
    {
        if (gameSystem != null)
        {
            return;
        }
        gameSystem = new GameRuntime();
    }

    @Override
    public Node getRoot()
    {
        return scenes.getRoot();
    }

    public void update()
    {
        scenes.update();
    }

    public void paint(Graphics2D g)
    {
        scenes.paint(g);
    }
}
