package chess.view;

import chess.ChessApp;
import chess.SaveSession;
import chess.TableSurfaceNode;
import chess.net.NetApi;
import framework.Animation;
import framework.GlassTheme;
import framework.InputRouter;
import framework.ListRowNode;
import framework.MouseAction;
import framework.MouseActionType;
import framework.Node;
import framework.Scene;
import framework.ScrollView;
import framework.UiAssembly;
import framework.UiFactory;
import framework.Vec2;
import framework.fx.CircleReveal;
import framework.fx.MagnetPull;
import framework.fx.MeshBlobs;
import framework.fx.Toast;
import framework.widget.Button;
import framework.widget.GlassElement;
import framework.widget.TextElement;
import framework.widget.TextLayout;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Function: 局域网联机大厅 —— 扫房间 / 新建房间 / 双击入房, 连接建立后停掉发现包。
 * <p>网络层只往外吐纯文本, 本场景只把 "ROOM 名@IP:端口" 渲染成列表行;
 * 连上后调用 GameScene.startNetGame 转入对局场景, 走子与棋规由 GameScene 负责。
 * <p>Caller: MenuScene 的「局域网联机」按钮通过 SceneManager.switchTo 进入。
 */
public class NetLobbyScene
{
    public static final String NAME = "netlobby";

    /** 尺寸全部沿用 SaveScene 的取值, 两个列表界面视觉一致。 */
    private static final int CARD_W = 400;
    private static final int CARD_H = 460;
    private static final int ROW_W = 320;
    private static final int ROW_H = 58;
    private static final int ROW_PITCH = ROW_H + 8;
    private static final int ROW_GAP = 8;
    private static final int ROW_COUNT = 4;
    private static final int LIST_X = 40;
    private static final int LIST_Y = 96;
    private static final int BTN_Y = 400;
    private static final int BTN_W = 150;
    private static final int BTN_H = 42;
    private static final String ROOM_PREFIX = "ROOM ";

    private final SceneManager scenes;
    private final GameScene game;
    private final SaveSession saves;
    private final Scene scene;
    private final NetApi net = NetApi.getInstance();
    private final ScrollView roomList;
    private final Node emptyHint = new Node();
    private final List<ListRowNode> rows = new ArrayList<>();
    private final List<String> rooms = new ArrayList<>();
    private final Set<String> seen = new LinkedHashSet<>();
    private boolean hosting;
    private boolean connected;

    public NetLobbyScene(SceneManager scenes, GameScene game, SaveSession saves)
    {
        this.scenes = scenes;
        this.game = game;
        this.saves = saves;
        scene = new Scene(NAME);
        Node root = scene.getRoot();

        TableSurfaceNode desk = new TableSurfaceNode(ChessApp.SCREEN_W, ChessApp.SCREEN_H);
        UiAssembly.addBackdrop(root, desk);
        desk.addAnimation(new MeshBlobs());

        Node card = new Node();
        card.setSize(new Vec2(CARD_W, CARD_H));
        card.setPosition(new Vec2((ChessApp.STAGE_W - CARD_W) / 2.0, (ChessApp.STAGE_H - CARD_H) / 2.0));
        card.addElement(new GlassElement(CARD_W, CARD_H, GlassTheme.RADIUS_OUTER));
        Node stage = new Node();
        stage.setSize(new Vec2(ChessApp.STAGE_W, ChessApp.STAGE_H));
        stage.setPosition(new Vec2(ChessApp.STAGE_X, ChessApp.STAGE_Y));
        root.addChild(stage);
        stage.addChild(card);

        // createLabel 以给定 x 为文本中心, 标题必须取卡片中线, 否则会溢出卡片左边缘。
        UiFactory.createLabel(card, "局 域 网 联 机", CARD_W / 2, 42, GlassTheme.KEY_TITLE_TEXT);
        UiFactory.createLabel(card, "双击房间加入 · 同一局域网", CARD_W / 2, 72, GlassTheme.KEY_CAPTION_TEXT);

        roomList = new ScrollView(ROW_W, ROW_COUNT * ROW_PITCH - ROW_GAP, ROW_PITCH / 2.0);
        roomList.setPosition(new Vec2(LIST_X, LIST_Y));
        roomList.addMouseReaction(this::onRoomListMouse);
        card.addChild(roomList);

        emptyHint.setPosition(new Vec2(LIST_X + 12, LIST_Y + 32));
        emptyHint.setHitTestEnabled(false);
        card.addChild(emptyHint);

        UiFactory.createPrimaryButton(card, "新建房间", LIST_X, BTN_Y, 132, BTN_H, 12, this::host);
        Button refreshBtn = UiFactory.createGlassButton(card, "刷 新", LIST_X + 142, BTN_Y, 86, BTN_H, 12, this::rescan);
        Button backBtn = UiFactory.createGlassButton(card, "返 回", LIST_X + 238, BTN_Y, 82, BTN_H, 12, this::back);
        MagnetPull.attachTo(refreshBtn);
        MagnetPull.attachTo(backBtn);

        // 每帧在网络线程之外(EDT)取队列, 网络层只塞字符串, 这里统一翻译成 UI 动作。
        Animation poller = new Animation()
        {
            @Override
            protected void onFrame(int frameIndex)
            {
                pollNet();
            }
        };
        poller.setEndByFrame(Integer.MAX_VALUE);
        root.addAnimation(poller);

        scene.setOnEnter(() ->
        {
            hosting = false;
            connected = false;
            rooms.clear();
            seen.clear();
            roomList.resetScroll();
            refresh();
            net.setDisplayName(saves.getUser());
            net.setReceiving(true);
            UiAssembly.fadeInScene(root, card);
        });
        scene.setOnExit(() ->
        {
            // 联机已进对局(connected=true)时只清大厅状态, 保留 peer 连接给 GameScene 走子;
            // 否则(纯退出/未连上)彻底 leave 拆房停发现。
            if (!connected)
            {
                net.leave();
            }
        });
        scene.setExitRequest(this::back);
    }

    public Scene scene()
    {
        return scene;
    }

    /** Function: 重建房间列表; 空列表时显示状态提示。 */
    private void refresh()
    {
        roomList.getContent().clearChildren();
        rows.clear();
        for (int i = 0; i < rooms.size(); i++)
        {
            String label = rooms.get(i).substring(ROOM_PREFIX.length());
            ListRowNode row = new ListRowNode(ROW_W, ROW_H);
            row.setPosition(new Vec2(0, i * ROW_PITCH));
            Node text = new Node();
            text.setPosition(new Vec2(14, 12));
            text.addElement(new TextElement(new TextLayout(label, new Vec2(0, 0), true), GlassTheme.KEY_BODY_TEXT));
            row.addChild(text);
            rows.add(row);
            roomList.getContent().addChild(row);
        }
        roomList.setContentHeight(Math.max(1, rooms.size() * ROW_PITCH - ROW_GAP));

        emptyHint.clearElements();
        String hint = connected ? "已连接 · 进入对局…"
                : hosting ? "房间已创建 · 等待加入…"
                : "没有扫描到房间";
        emptyHint.addElement(new TextElement(new TextLayout(hint, new Vec2(0, 0), true), GlassTheme.KEY_TEXT_MUTED));
        emptyHint.setVisible(rooms.isEmpty());
    }

    private void onRoomListMouse(MouseAction action)
    {
        MouseActionType type = action.action();
        int index = rowAt(action.localY());
        if (type == MouseActionType.NONE || type == MouseActionType.EXIT)
        {
            for (int i = 0; i < rows.size(); i++)
            {
                rows.get(i).setHoveredState(i == index);
            }
            return;
        }
        if (index < 0)
        {
            return;
        }
        if (type == MouseActionType.LEFT_PRESS)
        {
            InputRouter.getInstance().setFocused(rows.get(index));
        }
        else if (type == MouseActionType.CLICK)
        {
            join(index);
        }
    }

    private int rowAt(double viewportY)
    {
        double contentY = viewportY + roomList.getScrollOffset();
        if (contentY < 0)
        {
            return -1;
        }
        int index = (int) Math.floor(contentY / ROW_PITCH);
        if (index >= rows.size() || contentY - index * ROW_PITCH > ROW_H)
        {
            return -1;
        }
        return index;
    }

    private void host()
    {
        if (connected)
        {
            return;
        }
        net.hostGame();
        hosting = true;
        rooms.clear();
        seen.clear();
        refresh();
    }

    private void rescan()
    {
        if (connected || hosting)
        {
            return;
        }
        rooms.clear();
        seen.clear();
        refresh();
        net.setReceiving(false);
        net.setReceiving(true);
    }

    private void join(int index)
    {
        if (connected || hosting || index < 0 || index >= rooms.size())
        {
            return;
        }
        net.joinRoom(rooms.get(index));
    }

    private void back()
    {
        scenes.switchTo(MenuScene.NAME, new CircleReveal(12, 14, GlassTheme.BLACK));
    }

    private void pollNet()
    {
        String line;
        while ((line = net.pollReceived()) != null)
        {
            if (line.startsWith(ROOM_PREFIX))
            {
                if (hosting || connected || !seen.add(line))
                {
                    continue;
                }
                rooms.add(line);
                refresh();
            }
            else if (line.equals("CONNECTED"))
            {
                connected = true;
                rooms.clear();
                seen.clear();
                net.enterRoom();
                game.startNetGame(hosting);
            }
            else if (line.equals("HOST_FAILED"))
            {
                hosting = false;
                refresh();
                toast("建房失败 · 端口可能被占用");
            }
            else if (line.equals("JOIN_FAILED"))
            {
                toast("加入失败 · 房间可能已关闭");
            }
            else if (line.equals("DISCONNECTED"))
            {
                connected = false;
                net.setReceiving(true);
                toast("对方已断开 · 重新扫描中");
            }
        }
    }

    private void toast(String text)
    {
        Toast.show(scene.getRoot(), text, ChessApp.SCREEN_W / 2.0, 24, GlassTheme.KEY_BODY_TEXT);
    }
}
