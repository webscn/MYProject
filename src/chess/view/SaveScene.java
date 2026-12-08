package chess.view;

import chess.TableSurfaceNode;
import chess.SaveSlotStore;
import chess.SaveSession;

import framework.MouseAction;
import framework.MouseActionType;
import framework.EasingCurve;
import framework.GameConstants;
import chess.ChessApp;
import framework.Node;
import framework.Vec2;
import framework.ValueTween;
import framework.VecTween;
import framework.InputRouter;
import framework.Scene;
import framework.ScrollView;
import framework.SoundPlayer;
import framework.GlassTheme;
import framework.UiFactory;
import framework.UiAssembly;
import framework.fx.ErrorShake;
import framework.fx.MeshBlobs;
import framework.fx.Toast;
import framework.fx.WipeTransition;
import framework.widget.Button;
import framework.widget.GlassElement;
import framework.widget.TextElement;
import framework.widget.TextLayout;
import framework.ListRowNode;
import java.util.ArrayList;
import java.util.List;
public class SaveScene
{
    public static final String NAME = "save";
    private static final int ROW_HEIGHT = 58;
    private static final int ROW_GAP = 8;
    private static final int ROW_PITCH = ROW_HEIGHT + ROW_GAP;
    private static final int ROW_WIDTH = 320;
    private static final int ROW_COUNT = 4;
    private static final int LIST_X = 40;
    private static final int LIST_Y = 96;
    private final SaveSession saves;
    private final GameScene game;
    private final Scene scene;
    private Node stage;
    private final List<Integer> slots = new ArrayList<>();
    private ScrollView saveList;
    private final List<ListRowNode> rows = new ArrayList<>();
    private final List<Button> rowDeletes = new ArrayList<>();
    private final List<Button> rowCancels = new ArrayList<>();
    private int menuRow = -1;
    private Node card;
    public SaveScene(SceneManager scenes, SaveSession saves, GameScene game)
    {
        this.saves = saves;
        this.game = game;
        this.scene = new Scene(NAME);
        Node saveRoot = scene.getRoot();
        TableSurfaceNode desk = new TableSurfaceNode(ChessApp.SCREEN_W, ChessApp.SCREEN_H);
        UiAssembly.addBackdrop(saveRoot, desk);
        desk.addAnimation(new MeshBlobs());
        Node card = new Node();
        card.setSize(new Vec2(400, 460));
        card.setPosition(new Vec2(215, 120));
        this.card = card;
        card.addElement(new GlassElement(400, 460, GlassTheme.RADIUS_OUTER));
        stage = new Node();
        stage.setSize(new Vec2(ChessApp.STAGE_W, ChessApp.STAGE_H));
        stage.setPosition(new Vec2(ChessApp.STAGE_X, ChessApp.STAGE_Y));
        saveRoot.addChild(stage);
        stage.addChild(card);
        saveList = new ScrollView(ROW_WIDTH, ROW_COUNT * ROW_PITCH - ROW_GAP, ROW_PITCH / 2.0);
        saveList.setPosition(new Vec2(LIST_X, LIST_Y));
        saveList.addMouseReaction(this::onSaveListMouse);
        card.addChild(saveList);
        UiFactory.createGlassButton(card, "返 回", 150, 400, 100, 42, 12, () -> scenes.switchTo(MenuScene.NAME, new WipeTransition(12, 14, GlassTheme.BLACK)));
        scene.setOnEnter(() ->
        {
            refresh(-1);
            UiAssembly.fadeInScene(saveRoot, card);
        });
    }
    public Scene scene()
    {
        return scene;
    }
    /** Function: 重建列表; reflowFrom>=0 时, 该下标及之后的行从下方滑上来补位。 */
    private void refresh(int reflowFrom)
    {
        InputRouter.getInstance().setFocused(null);
        saveList.getContent().clearChildren();
        rows.clear();
        rowDeletes.clear();
        rowCancels.clear();
        menuRow = -1;
        slots.clear();
        for (int slot : saves.usedSlots())
        {
            SaveSlotStore.Snapshot snapshot = saves.load(slot);
            if (snapshot == null)
            {
                continue;
            }
            slots.add(slot);
            String title = "存档 " + slot + (snapshot.aiGame() ? " · 人机" : " · 双人") + " · "
                    + (snapshot.redTurn() ? "红先" : "黑先");
            String subInfo = SaveSlotStore.formatSavedAt(snapshot.savedAt()) + " · 第 "
                    + snapshot.history().size() + " 手";
            final int index = rows.size();
            ListRowNode row = new ListRowNode(ROW_WIDTH, ROW_HEIGHT);
            row.setPosition(new Vec2(0, index * ROW_PITCH));
            Node titleNode = new Node();
            titleNode.setPosition(new Vec2(18, 21));
            titleNode.addElement(new TextElement(new TextLayout(title, new Vec2(0, 0), true), 66));
            row.addChild(titleNode);
            Node subNode = new Node();
            subNode.setPosition(new Vec2(18, 42));
            subNode.addElement(new TextElement(new TextLayout(subInfo, new Vec2(0, 0), true), 70));
            row.addChild(subNode);
            Button delete = UiFactory.createGlassButton(row, "删 除", 0, 0, ROW_WIDTH / 2, ROW_HEIGHT, 0, () ->
            {
                showContext(-1);
                onRowDelete(index);
            });
            Button cancel = UiFactory.createGlassButton(row, "取 消", ROW_WIDTH / 2, 0, ROW_WIDTH - ROW_WIDTH / 2, ROW_HEIGHT, 0, () -> showContext(-1));
            delete.setAnchor(new Vec2(ROW_WIDTH / 4.0, ROW_HEIGHT / 2.0));
            cancel.setAnchor(new Vec2(ROW_WIDTH / 2.0 + ROW_WIDTH / 4.0, ROW_HEIGHT / 2.0));
            delete.setVisible(false);
            cancel.setVisible(false);
            rows.add(row);
            rowDeletes.add(delete);
            rowCancels.add(cancel);
            saveList.getContent().addChild(row);
            if (reflowFrom >= 0 && index >= reflowFrom)
            {
                row.setVisualOffset(new Vec2(0, ROW_PITCH));
                row.addAnimation(new VecTween(row::getVisualOffset, row::setVisualOffset,
                        new Vec2(0, 0), GameConstants.SAVE_REFLOW_FRAMES)
                        .by(EasingCurve.EASE_OUT_CUBIC));
            }
            saveList.setContentHeight(rows.size() * ROW_PITCH - ROW_GAP);
        }
        /* 删除后定位到补位的那一行(删的是末尾则落到新的末尾), 而不是当前对局存档 ——
         * 后者可能在列表靠后, ensureVisible 会把视口一路滚到底, 看着像"跳到最后一条"。
         * 进场/普通刷新仍按老逻辑高亮当前对局存档。 */
        int row = reflowFrom >= 0
                ? Math.min(reflowFrom, rows.size() - 1)
                : slots.indexOf(saves.getCurrentSlot());
        if (row >= 0)
        {
            InputRouter.getInstance().setFocused(rows.get(row));
            saveList.ensureVisible(row * ROW_PITCH, row * ROW_PITCH + ROW_HEIGHT);
        }
    }
    private void onSaveListMouse(MouseAction action)
    {
        MouseActionType type = action.action();
        int index = rowAt(action.localY());
        if (type == MouseActionType.NONE || type == MouseActionType.EXIT)
        {
            int hovered = type == MouseActionType.NONE ? index : -1;
            for (int i = 0; i < rows.size(); i++)
            {
                rows.get(i).setHoveredState(i == hovered);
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
            SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CLICK);
        }
        else if (type == MouseActionType.DOUBLE_CLICK)
        {
            onRowOpen(index);
        }
        else if (type == MouseActionType.RPRESS)
        {
            showContext(index);
        }
    }
    private int rowAt(double viewportY)
    {
        double contentY = viewportY + saveList.getScrollOffset();
        if (contentY < 0)
        {
            return -1;
        }
        int index = (int) Math.floor(contentY / ROW_PITCH);
        if (index >= rows.size() || contentY - index * ROW_PITCH > ROW_HEIGHT)
        {
            return -1;
        }
        return index;
    }
    private void showContext(int index)
    {
        if (menuRow >= 0 && menuRow < rowDeletes.size())
        {
            rowDeletes.get(menuRow).setVisible(false);
            rowCancels.get(menuRow).setVisible(false);
        }
        menuRow = -1;
        if (index < 0 || index >= rows.size())
        {
            return;
        }
        menuRow = index;
        // 删除/取消两个子按钮: 淡入 + 中心缩放弹出现身。
        for (Button button : new Button[]{rowDeletes.get(index), rowCancels.get(index)})
        {
            button.removeAnimationsOfType(ValueTween.class);
            button.setVisible(true);
            button.setOpacity(0);
            button.setVisualScaleMultiplier(GameConstants.SAVE_MENU_POP_SCALE);
            button.addAnimation(new ValueTween(button::getOpacity, button::setOpacity, 1,
                    GameConstants.SAVE_MENU_POP_FRAMES).by(EasingCurve.EASE_OUT_QUAD));
            button.addAnimation(new ValueTween(button::getVisualScaleMultiplier, button::setVisualScaleMultiplier,
                    1, GameConstants.SAVE_MENU_POP_FRAMES).by(EasingCurve.EASE_OUT_BACK));
        }
    }
    private void onRowOpen(int index)
    {
        int slot = index >= 0 && index < slots.size() ? slots.get(index) : -1;
        if (slot < 0)
        {
            return;
        }
        SaveSlotStore.Snapshot snapshot = saves.load(slot);
        if (snapshot == null)
        {
            return;
        }
        game.enterFromSave(slot, snapshot);
    }
    private void onRowDelete(int index)
    {
        int slot = index >= 0 && index < slots.size() ? slots.get(index) : -1;
        if (slot < 0)
        {
            return;
        }
        if (!SaveSlotStore.deleteSlot(slot, saves.getUser()))
        {
            Toast.show(stage, "删除失败, 请重试", 415, 92, 15);
            ErrorShake.playOn(card);
            return;
        }
        if (saves.getCurrentSlot() == slot)
        {
            saves.clearCurrentSlot();
        }
        refresh(index);
    }
}
