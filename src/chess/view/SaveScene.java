package chess.view;

import chess.TableSurfaceNode;
import chess.SaveSlotStore;
import chess.SaveSession;

import framework.MouseAction;
import framework.MouseActionType;
import framework.Node;
import framework.Vec2;
import framework.InputRouter;
import framework.Scene;
import framework.ScrollView;
import framework.SoundPlayer;
import framework.UiFactory;
import framework.UiAssembly;
import framework.fx.FadeTransition;
import framework.widget.Button;
import framework.widget.ShapeElement;
import framework.widget.TextElement;
import framework.widget.TextLayout;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/** Function: 存档场景 —— 列出当前用户的存档, 新建/读取/删除。
 *  列表只是"一个可滚动的 Node + 若干行 Node", 行长什么样、点了算什么, 全部写在这里。
 *  <p>Caller: GameRuntime 组装时 new 一次并注册到 SceneManager */
public class SaveScene
{
    public static final String NAME = "save";

    private static final int ROW_HEIGHT = 58;
    private static final int ROW_WIDTH = 320;
    private static final int ROW_COUNT = 5;

    private final SceneManager scenes;
    private final SaveSession saves;
    private final GameScene game;
    private final Scene scene;

    /** 行号到存档号的映射: 第 0 行固定是"新游戏" */
    private final List<Integer> slots = new ArrayList<>();

    private ScrollView saveList;
    private final List<Node> rowBgs = new ArrayList<>();
    private final List<Button> rowDeletes = new ArrayList<>();
    private final List<Button> rowCancels = new ArrayList<>();
    private int rowCount = 0;
    private int selectedRow = -1;
    private int hoveredRow = -1;
    private int menuRow = -1;

    public SaveScene(SceneManager scenes, SaveSession saves, GameScene game)
    {
        this.scenes = scenes;
        this.saves = saves;
        this.game = game;
        this.scene = new Scene(NAME);

        Node saveRoot = scene.getRoot();
        TableSurfaceNode desk = new TableSurfaceNode(830, 700);
        desk.addMouseReaction(action ->
        {
            if (action.action() == MouseActionType.LEFT_RELEASE)
            {
                selectRow(-1);
            }
        });
        UiAssembly.addBackdrop(saveRoot, desk);

        Node card = new Node();
        card.setSize(new Vec2(400, 460));
        card.setPosition(new Vec2(215, 120));
        card.addElement(new ShapeElement(UiFactory.createRoundedRect(400, 460), 21));
        UiAssembly.addRoundedCardBorder(card, 400, 460);
        saveRoot.addChild(card);

        UiFactory.createLabel(card, "存 档", 200, 56, 16);
        saveList = new ScrollView(ROW_WIDTH, ROW_COUNT * ROW_HEIGHT, ROW_HEIGHT / 2.0);
        saveList.setPosition(new Vec2(40, 96));
        saveList.addMouseReaction(this::onSaveListMouse);
        card.addChild(saveList);
        UiFactory.createButton(card, "返 回", 150, 400, 100, 40, () -> scenes.switchTo(MenuScene.NAME, new FadeTransition(12, 2, 12)));
        scene.setOnEnter(() ->
        {
            refresh();
            UiAssembly.fadeInScene(saveRoot, card);
        });
    }

    public Scene scene()
    {
        return scene;
    }

    private void refresh()
    {
        InputRouter.getInstance().setFocused(null);
        saveList.getContent().clearChildren();
        rowBgs.clear();
        rowDeletes.clear();
        rowCancels.clear();
        rowCount = 0;
        selectedRow = -1;
        hoveredRow = -1;
        menuRow = -1;
        slots.clear();

        addRow("＋ 新游戏", "新建一档空槽位");
        for (int slot : saves.usedSlots())
        {
            SaveSlotStore.Snapshot snapshot = SaveSlotStore.load(slot);
            if (snapshot == null)
            {
                continue;
            }
            slots.add(slot);
            addRow("存档 " + slot + (snapshot.aiGame() ? " · 人机" : " · 双人") + " · "
                            + (snapshot.redTurn() ? "红先" : "黑先"),
                    SaveSlotStore.formatSavedAt(snapshot.savedAt()) + " · 第 " + snapshot.history().size() + " 手");
        }
        int row = slots.indexOf(saves.getCurrentSlot());
        if (row >= 0)
        {
            selectRow(row + 1);
        }
    }

    /** 一行 = 一个普通 Node: 底色 + 标题 + 副信息 + 右键时出现的两个按钮 */
    private void addRow(String title, String subInfo)
    {
        final int index = rowCount;
        Node background = new Node();
        Node row = new Node();
        row.setSize(new Vec2(ROW_WIDTH, ROW_HEIGHT));
        row.setPosition(new Vec2(0, index * ROW_HEIGHT));
        row.addChild(background);

        Node titleNode = new Node();
        titleNode.setPosition(new Vec2(18, 21));
        titleNode.addElement(new TextElement(new TextLayout(title, new Vec2(0, 0), true), 24));
        row.addChild(titleNode);

        Node subNode = new Node();
        subNode.setPosition(new Vec2(18, 42));
        subNode.addElement(new TextElement(new TextLayout(subInfo, new Vec2(0, 0), true), 25));
        row.addChild(subNode);

        Button delete = UiFactory.createButton(row, "删 除", 0, 0, ROW_WIDTH / 2, ROW_HEIGHT, true, false, 5, 8, 34, 15, () ->
        {
            closeContext();
            onRowDelete(index);
        });
        Button cancel = UiFactory.createButton(row, "取 消", ROW_WIDTH / 2, 0, ROW_WIDTH - ROW_WIDTH / 2, ROW_HEIGHT, false, true,
                6, 9, 35, 15, this::closeContext);
        delete.setVisible(false);
        cancel.setVisible(false);

        rowBgs.add(background);
        rowDeletes.add(delete);
        rowCancels.add(cancel);
        rowCount++;
        saveList.getContent().addChild(row);
        saveList.setContentHeight(rowCount * ROW_HEIGHT);
    }

    private void selectRow(int index)
    {
        int previous = selectedRow;
        selectedRow = index;
        refreshRow(previous);
        refreshRow(index);
    }

    private void setHoveredRow(int index)
    {
        if (hoveredRow == index)
        {
            return;
        }
        int previous = hoveredRow;
        hoveredRow = index;
        refreshRow(previous);
        refreshRow(index);
    }

    private void refreshRow(int index)
    {
        if (index < 0 || index >= rowBgs.size())
        {
            return;
        }
        Node background = rowBgs.get(index);
        background.clearElements();
        if (index == selectedRow)
        {
            background.addElement(new ShapeElement(new Rectangle(0, 0, ROW_WIDTH, ROW_HEIGHT), 29));
        }
        else if (index == hoveredRow)
        {
            background.addElement(new ShapeElement(new Rectangle(0, 0, ROW_WIDTH, ROW_HEIGHT), 28));
        }
    }

    /** 存档列表唯一的回调: 算出点到了第几行, 再决定"选中 / 打开 / 右键菜单" */
    private void onSaveListMouse(MouseAction action)
    {
        MouseActionType type = action.action();
        int index = rowAt(action.localY());
        if (type == MouseActionType.NONE || type == MouseActionType.EXIT)
        {
            setHoveredRow(type == MouseActionType.NONE ? index : -1);
            return;
        }
        if (index < 0)
        {
            return;
        }
        if (type == MouseActionType.LEFT_PRESS)
        {
            selectRow(index);
        }
        else if (type == MouseActionType.CLICK)
        {
            SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CLICK);
        }
        else if (type == MouseActionType.DOUBLE_CLICK)
        {
            onRowOpen(index);
        }
        else if (type == MouseActionType.RPRESS)
        {
            openContext(index);
        }
    }

    /** 视口局部 Y 直接换算成行号: 内容容器被整体上移了 offset, 所以要加回来。
     *  <p>用 {@code localY} 而不是世界 Y, 否则会漏掉 saveList 祖先的偏移。 */
    private int rowAt(double viewportY)
    {
        double contentY = viewportY + saveList.getScrollOffset();
        int index = (int) Math.floor(contentY / ROW_HEIGHT);
        return index >= 0 && index < rowCount ? index : -1;
    }

    /** 业务规则: 第 0 行是"新游戏", 不给删除菜单 —— 这条规则只属于存档场景, 不该进框架 */
    private void openContext(int index)
    {
        closeContext();
        if (index <= 0 || index >= rowCount)
        {
            return;
        }
        menuRow = index;
        rowDeletes.get(index).setVisible(true);
        rowCancels.get(index).setVisible(true);
    }

    private void closeContext()
    {
        if (menuRow >= 0 && menuRow < rowDeletes.size())
        {
            rowDeletes.get(menuRow).setVisible(false);
            rowCancels.get(menuRow).setVisible(false);
        }
        menuRow = -1;
    }

    private void onRowOpen(int index)
    {
        if (index <= 0)
        {
            game.startNewGame();
            return;
        }
        int slot = slots.get(index - 1);
        SaveSlotStore.Snapshot snapshot = saves.load(slot);
        if (snapshot == null)
        {
            return;
        }
        game.enterFromSave(slot, snapshot);
    }

    private void onRowDelete(int index)
    {
        if (index <= 0 || index - 1 >= slots.size())
        {
            return;
        }
        int slot = slots.get(index - 1);
        if (!SaveSlotStore.deleteSlot(slot))
        {
            return;
        }
        if (saves.getCurrentSlot() == slot)
        {
            saves.clearCurrentSlot();
        }
        refresh();
    }
}
