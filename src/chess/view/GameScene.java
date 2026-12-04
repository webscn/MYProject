package chess.view;

import chess.ChessBoardNode;
import chess.BoardState;
import chess.TableSurfaceNode;
import chess.MoveHintNode;
import chess.MoveRecord;
import chess.PieceGlyphs;
import chess.ChessPieceNode;
import chess.Rules;
import chess.SaveSlotStore;
import chess.SaveSession;

import framework.DelayedAction;
import framework.EasingCurve;
import framework.Focusable;
import framework.MouseAction;
import framework.MouseActionType;
import framework.Node;
import framework.Vec2;
import framework.InputRouter;
import framework.Scene;
import framework.ScrollView;
import framework.SoundPlayer;
import framework.ValueTween;
import framework.UiFactory;
import framework.UiAssembly;
import framework.fx.FadeTransition;
import framework.widget.Button;
import framework.widget.ShapeElement;
import framework.widget.TextElement;
import framework.widget.TextLayout;

import java.awt.Rectangle;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Function: 对局场景 —— 棋盘装配、走子判定、终局判定、棋谱与回档, 全部 UI 副作用集中在这里。
 *  <p>Caller: GameRuntime 组装时 new 一次并注册到 SceneManager; SaveScene 读档时调 enterFromSave
 *  <p>注意: build() 里向全局 InputRouter 注册了焦点反应, 所以本类只允许构造一次 */
public class GameScene
{
    public static final String NAME = "game";

    private static final String[][] OPENING =
    {
        {"車", "馬", "象", "士", "將", "士", "象", "馬", "車"},
        {"", "", "", "", "", "", "", "", ""},
        {"", "炮", "", "", "", "", "", "炮", ""},
        {"卒", "", "卒", "", "卒", "", "卒", "", "卒"},
        {"", "", "", "", "", "", "", "", ""},
        {"", "", "", "", "", "", "", "", ""},
        {"兵", "", "兵", "", "兵", "", "兵", "", "兵"},
        {"", "炮", "", "", "", "", "", "炮", ""},
        {"", "", "", "", "", "", "", "", ""},
        {"車", "馬", "相", "仕", "帥", "仕", "相", "馬", "車"}
    };

    private final SceneManager scenes;
    private final SaveSession saves;
    private final Scene scene;

    private Node root;
    private ChessBoardNode boardNode;
    private int[][] boardData = new int[10][9];
    private final List<MoveHintNode> hintNodes = new ArrayList<>();
    private BoardState boardState = new BoardState();
    private final Map<Integer, ChessPieceNode> pieceMap = new HashMap<>();
    private static final int MOVE_ROW_HEIGHT = 26;

    private ScrollView moveList;
    private final List<Node> moveRows = new ArrayList<>();
    private final List<Node> moveRowBgs = new ArrayList<>();
    private int selectedMoveRow = -1;
    private int hoveredMoveRow = -1;
    private final List<MoveRecord> history = new ArrayList<>();
    private boolean gameOver = false;
    private Node resultLayer;
    private Node resultText;
    private Focusable presentFocused = null;

    public GameScene(SceneManager scenes, SaveSession saves)
    {
        this.scenes = scenes;
        this.saves = saves;
        this.scene = new Scene(NAME);
        assembleScene();
    }

    public Scene scene()
    {
        return scene;
    }

    private void assembleScene()
    {
        root = scene.getRoot();
        TableSurfaceNode desk = new TableSurfaceNode(830, 700);
        root.addChild(desk);
        desk.addMouseReaction(action ->
        {
            if (action.action() == MouseActionType.LEFT_RELEASE)
            {
                InputRouter.getInstance().setFocused(null);
                selectMoveRow(-1);
            }
        });
        boardNode = new ChessBoardNode();
        desk.addChild(boardNode);
        resultLayer = new Node();
        resultLayer.setSize(boardNode.getSize());
        resultLayer.setPosition(boardNode.getPosition());
        resultLayer.addElement(new ShapeElement(UiFactory.createRoundedRect((int) boardNode.getSize().x(),
                (int) boardNode.getSize().y()), 21));

        Node resultPlate = new Node();
        resultPlate.setSize(new Vec2(0, 0));
        resultPlate.setPosition(new Vec2(resultLayer.getSize().x() / 2.0 - 160, resultLayer.getSize().y() / 2.0 - 40));
        resultPlate.addElement(new ShapeElement(UiFactory.createRoundedRect(320, 80), 4));
        UiAssembly.addCardBorder(resultPlate, 320, 80);
        resultLayer.addChild(resultPlate);
        resultText = new Node();
        resultText.setSize(new Vec2(0, 0));
        resultText.setPosition(new Vec2(resultLayer.getSize().x() / 2.0, resultLayer.getSize().y() / 2.0));
        resultLayer.addChild(resultText);
        resultLayer.setVisible(false);
        root.addChild(resultLayer);
        reset();
        boardNode.addMouseReaction(action ->
        {
            if (action.action() == MouseActionType.LEFT_PRESS)
            {
                // 棋盘自己的局部坐标, 由框架按祖先链换算好; 不再手减 PAD
                Vec2 p = action.localPoint();
                Vec2 cell = boardNode.localPointToCellIndex(p);
                if (cell == null)
                {
                    InputRouter.getInstance().setFocused(null);
                    return;
                }
                moveJudge((int) cell.y(), (int) cell.x());
            }
        });
        attachFocusReaction();

        Node notationCard = new Node();
        notationCard.setSize(new Vec2(200, 560));
        notationCard.setPosition(new Vec2(608, 36));
        notationCard.addElement(new ShapeElement(UiFactory.createRoundedRect(200, 560), 21));
        UiAssembly.addCardBorder(notationCard, 200, 560);
        root.addChild(notationCard);
        UiFactory.createLabel(notationCard, "棋 谱", 100, 30, 16);
        moveList = new ScrollView(180, 490, MOVE_ROW_HEIGHT / 2.0);
        moveList.setPosition(new Vec2(10, 56));
        moveList.addMouseReaction(this::onMoveListMouse);
        notationCard.addChild(moveList);
        Button menuBtn = new Button();
        menuBtn.setSize(new Vec2(120, 40));
        menuBtn.setPosition(new Vec2(648, 610));
        menuBtn.setClipFromElementShapes();
        menuBtn.setStateElements
        (
            new ShapeElement(UiFactory.createRoundedRect(120, 40), 1),
            new ShapeElement(UiFactory.createRoundedRect(120, 40), 3),
            new ShapeElement(UiFactory.createRoundedRect(120, 40), 2)
        );
        UiFactory.pressScale(menuBtn, 120, 40);
        menuBtn.addMouseReaction(action ->
        {
            if (action.action() == MouseActionType.CLICK)
            {
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CLICK);
                scene.requestExit();
            }
        });
        root.addChild(menuBtn);
        UiFactory.createLabel(menuBtn, "返回菜单", 60, 20, 15);
        scene.setExitRequest(() -> scenes.switchTo(MenuScene.NAME, new FadeTransition(12, 2, 12)));
        scene.setOnReset(this::reset);
        scene.setOnExit(this::onExitSnapshot);
    }

    /** 焦点高亮 + 合法落点提示; 注册到全局 InputRouter, 全程序只执行一次 */
    private void attachFocusReaction()
    {
        InputRouter.getInstance().addFocusReaction(focus ->
        {
            if (presentFocused != null)
            {
                presentFocused.setUnfocused();
            }
            presentFocused = focus;
            clearHints();
            if (focus == null)
            {
                return;
            }
            focus.setFocused();
            if (focus instanceof ChessPieceNode piece)
            {
                int[] cell = cellIndexAt(piece.getPosition());
                int fr = cell[0];
                int fc = cell[1];
                for (int tr = 0; tr < 10; tr++)
                {
                    for (int tc = 0; tc < 9; tc++)
                    {
                        if (tr == fr && tc == fc)
                        {
                            continue;
                        }
                        if (boardData[tr][tc] != 0 && (boardData[tr][tc] < 17) == (boardData[fr][fc] < 17))
                        {
                            continue;
                        }
                        if (!Rules.isLegal(boardData, fr, fc, tr, tc))
                        {
                            continue;
                        }
                        boolean capture = boardData[tr][tc] != 0;
                        int d = capture ? 30 : 18;
                        MoveHintNode hint = new MoveHintNode();
                        hint.setPosition(new Vec2(ChessBoardNode.PAD + (int) ChessBoardNode.cellCenterX(tc) - d / 2, ChessBoardNode.PAD + (int) ChessBoardNode.cellCenterY(tr) - d / 2));
                        if (capture)
                        {
                            Area ring = new Area(new Ellipse2D.Double(0, 0, d, d));
                            ring.subtract(new Area(new Ellipse2D.Double(6, 6, d - 12, d - 12)));
                            hint.addElement(new ShapeElement(ring, 12));
                        }
                        else
                        {
                            hint.addElement(new ShapeElement(new Ellipse2D.Double(0, 0, d, d), 11));
                        }
                        root.addChild(hint);
                        hintNodes.add(hint);
                        double dist = Math.hypot(tc - fc, tr - fr);
                        long delay = Math.round(dist * 3);
                        long total = delay + 8;
                        hint.setOpacity(0);
                        hint.addAnimation(new ValueTween(hint::getOpacity, hint::setOpacity, 1, total)
                                .by(t ->
                                {
                                    double start = delay / (double) total;
                                    double x = (t - start) / (1 - start);
                                    return x <= 0 ? 0 : EasingCurve.EASE_OUT_QUAD.apply(x >= 1 ? 1 : x);
                                }));
                    }
                }
            }
        });
    }

    /** 重开一局(不动存档号位); 场景 reset 也指这里 */
    public void reset()
    {
        InputRouter.getInstance().setFocused(null);
        presentFocused = null;
        clearHints();
        placePieces(openingBoard(), true);
    }

    /** 离开对局时: 先存盘, 再清掉提示层 */
    private void onExitSnapshot()
    {
        saves.snapshot(boardData, boardState.isRedTurn(), history);
        clearHints();
    }

    /** 从存档页点"新游戏": 占空号 + 立刻存一次 + 进对局 */
    public void startNewGame()
    {
        reset();
        saves.startNewRecord(boardData, boardState.isRedTurn(), history);
        scenes.switchTo(NAME, new FadeTransition(12, 2, 12));
    }

    /** 从存档页点某一行: 接管号位 + 载入棋盘与棋谱 + 进对局 */
    public void enterFromSave(int slot, SaveSlotStore.Snapshot snapshot)
    {
        InputRouter.getInstance().setFocused(null);
        presentFocused = null;
        clearHints();
        saves.useSlot(slot);
        placePieces(snapshot.board(), snapshot.redTurn());
        history.clear();
        history.addAll(snapshot.history());
        rebuildMoveList();
        scenes.switchTo(NAME, new FadeTransition(12, 2, 12));
    }

    private int[] cellIndexAt(Vec2 p)
    {
        int r = (int) Math.round((p.y() - ChessBoardNode.PAD - ChessBoardNode.MARGIN + 26) / (double) ChessBoardNode.CELL);
        int c = (int) Math.round((p.x() - ChessBoardNode.PAD - ChessBoardNode.MARGIN + 26) / (double) ChessBoardNode.CELL);
        return new int[]{r, c};
    }

    private void moveJudge(int tr, int tc)
    {
        clearMoveRowSelection();
        if (gameOver)
        {
            return;
        }
        if (tr < 0 || tr > 9 || tc < 0 || tc > 8)
        {
            return;
        }
        int[][] before = copyBoard(boardData);
        boolean moverRed = boardState.isRedTurn();
        BoardState.Outcome outcome = boardState.selectOrMoveAt(tr, tc);
        if (outcome == BoardState.Outcome.MOVED || outcome == BoardState.Outcome.CAPTURED)
        {
            if (Rules.isChecked(boardData, moverRed))
            {
                int moverRow = boardState.getFromRow();
                int moverCol = boardState.getFromCol();
                boardState.restore(before, moverRed);
                boardState.selectOrMoveAt(moverRow, moverCol);
                InputRouter.getInstance().setFocused(pieceMap.get(boardData[moverRow][moverCol]));
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_SELECT);
                return;
            }
        }
        switch (outcome)
        {
            case SELECTED:
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_SELECT);
                InputRouter.getInstance().setFocused(pieceMap.get(boardState.getBoard()[tr][tc]));
                break;
            case MOVED:
            case CAPTURED:
                if (boardState.getCapturedId() != 0)
                {
                    SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CAPTURE);
                    ChessPieceNode victim = pieceMap.remove(boardState.getCapturedId());
                    victim.addAnimation(new ValueTween(victim::getOpacity, victim::setOpacity, 0, 5).by(EasingCurve.EASE_OUT_QUAD));
                    victim.addAnimation(new DelayedAction(5, () -> victim.setVisible(false)));
                }
                else
                {
                    SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_MOVE);
                }
                pieceMap.get(boardState.getBoard()[boardState.getToRow()][boardState.getToCol()]).animateMoveTo(boardState.getToRow(), boardState.getToCol());
                recordMove(before, boardState.getFromRow(), boardState.getFromCol(), boardState.getToRow(), boardState.getToCol(), boardState.getCapturedId() != 0);
                InputRouter.getInstance().setFocused(null);
                checkGameEnd();
                break;
            case DESELECTED:
                InputRouter.getInstance().setFocused(null);
                break;
            case IGNORED:
                break;
        }
    }

    private void checkGameEnd()
    {
        boolean nextRed = boardState.isRedTurn();
        String side = nextRed ? "黑方胜" : "红方胜";
        if (Rules.isCheckmate(boardData, nextRed))
        {
            endGame(side + " · 将死");
        }
        else if (Rules.isStalemate(boardData, nextRed))
        {
            endGame(side + " · 困毙");
        }
    }

    private void endGame(String text)
    {
        gameOver = true;
        InputRouter.getInstance().setFocused(null);
        clearHints();
        resultText.clearElements();
        resultText.addElement(new TextElement(new TextLayout(text, new Vec2(0, 0)), 0));
        root.removeChild(resultLayer);
        root.addChild(resultLayer);
        resultLayer.setVisible(true);
        resultLayer.setOpacity(0);
        resultLayer.addAnimation(new ValueTween(resultLayer::getOpacity, resultLayer::setOpacity, 1, 15)
                .by(EasingCurve.EASE_OUT_QUAD));
    }

    private static int[][] openingBoard()
    {
        int[][] board = new int[10][9];
        for (int r = 0; r < 10; r++)
        {
            for (int c = 0; c < 9; c++)
            {
                if (!OPENING[r][c].isEmpty())
                {
                    board[r][c] = pieceIdAt(r, c);
                }
            }
        }
        return board;
    }

    private void clearPieces()
    {
        for (Node child : new ArrayList<>(root.getChildren()))
        {
            if (child instanceof ChessPieceNode piece)
            {
                piece.clearAnimations();
                piece.resetVisualOverridesRecursively();
                piece.setVisible(false);
                root.removeChild(piece);
            }
        }
        pieceMap.clear();
        for (int r = 0; r < 10; r++)
        {
            for (int c = 0; c < 9; c++)
            {
                boardData[r][c] = 0;
            }
        }
    }

    private void placePieces(int[][] source, boolean redTurn)
    {
        gameOver = false;
        if (resultLayer != null)
        {
            resultLayer.setVisible(false);
        }
        clearPieces();
        for (int r = 0; r < 10; r++)
        {
            for (int c = 0; c < 9; c++)
            {
                int id = source[r][c];
                if (id == 0)
                {
                    continue;
                }
                boardData[r][c] = id;
                ChessPieceNode piece = new ChessPieceNode(PieceGlyphs.glyphOf(id), id < 17);
                piece.setPosition(new Vec2(ChessBoardNode.PAD + (int) ChessBoardNode.cellCenterX(c) - 26, ChessBoardNode.PAD + (int) ChessBoardNode.cellCenterY(r) - 26));
                pieceMap.put(id, piece);
                root.addChild(piece);
                attachPieceReaction(piece);
            }
        }
        boardState.resetWith(boardData, redTurn);
        InputRouter.getInstance().reset();
    }

    private void attachPieceReaction(ChessPieceNode piece)
    {
        piece.addMouseReaction(action ->
        {
            if (action.action() == MouseActionType.LEFT_PRESS)
            {
                int[] cell = cellIndexAt(piece.getPosition());
                moveJudge(cell[0], cell[1]);
                piece.removeAnimationsOfType(ValueTween.class);
                piece.addAnimation(new ValueTween(piece::getVisualScaleMultiplier, piece::setVisualScaleMultiplier, 0.85, 20).by(EasingCurve.EASE_OUT_ELASTIC));
            }
            else if (action.action() == MouseActionType.ENTER)
            {
                piece.removeAnimationsOfType(ValueTween.class);
                piece.addAnimation(new ValueTween(piece::getVisualScaleMultiplier, piece::setVisualScaleMultiplier, 1.08, 10).by(EasingCurve.EASE_OUT_QUAD));
            }
            else if (action.action() == MouseActionType.LEFT_RELEASE)
            {
                piece.removeAnimationsOfType(ValueTween.class);
                piece.addAnimation(new ValueTween(piece::getVisualScaleMultiplier, piece::setVisualScaleMultiplier, 1, 20).by(EasingCurve.EASE_OUT_ELASTIC));
            }
            else if (action.action() == MouseActionType.EXIT)
            {
                piece.removeAnimationsOfType(ValueTween.class);
                piece.addAnimation(new ValueTween(piece::getVisualScaleMultiplier, piece::setVisualScaleMultiplier, 1, 20).by(EasingCurve.EASE_OUT_ELASTIC));
            }
        });
    }

    private void clearHints()
    {
        for (MoveHintNode hint : hintNodes)
        {
            root.removeChild(hint);
        }
        hintNodes.clear();
    }

    private void recordMove(int[][] before, int fromRow, int fromCol, int toRow, int toCol, boolean capture)
    {
        MoveRecord record = MoveRecord.fromMove(before, fromRow, fromCol, toRow, toCol, capture, copyBoard(boardData), boardState.isRedTurn());
        history.add(record);
        if (moveList == null)
        {
            return;
        }
        int index = history.size() - 1;
        addMoveRow("第 " + (index + 1) + " 手  " + record.text(), record.red() ? 26 : 27);
        moveList.ensureVisible(index * MOVE_ROW_HEIGHT, (index + 1) * MOVE_ROW_HEIGHT);
    }

    private void rewindTo(int index)
    {
        if (index < 0 || index >= history.size())
        {
            return;
        }
        int keep = index;
        int[][] before = keep == 0 ? openingBoard() : history.get(keep - 1).board();
        boolean redTurn = keep == 0 || history.get(keep - 1).redTurnAfter();
        history.subList(keep, history.size()).clear();
        InputRouter.getInstance().setFocused(null);
        presentFocused = null;
        clearHints();
        placePieces(before, redTurn);
        rebuildMoveList();
        saves.snapshot(boardData, boardState.isRedTurn(), history);
    }

    private void rebuildMoveList()
    {
        if (moveList == null)
        {
            return;
        }
        moveList.getContent().clearChildren();
        moveRows.clear();
        moveRowBgs.clear();
        selectedMoveRow = -1;
        hoveredMoveRow = -1;
        for (int i = 0; i < history.size(); i++)
        {
            MoveRecord record = history.get(i);
            addMoveRow("第 " + (i + 1) + " 手  " + record.text(), record.red() ? 26 : 27);
        }
        if (!history.isEmpty())
        {
            moveList.ensureVisible((history.size() - 1) * MOVE_ROW_HEIGHT, history.size() * MOVE_ROW_HEIGHT);
        }
    }

    /** 一行棋谱 = 一个普通 Node + 底色 + 文字; 点它要干什么, 全在这个回调里 */
    private void addMoveRow(String text, int titleKey)
    {
        int index = moveRows.size();
        Node background = new Node();
        Node row = new Node();
        row.setSize(new Vec2(180, MOVE_ROW_HEIGHT));
        row.setPosition(new Vec2(0, index * MOVE_ROW_HEIGHT));
        row.addChild(background);

        Node label = new Node();
        label.setPosition(new Vec2(18, MOVE_ROW_HEIGHT / 2.0));
        label.addElement(new TextElement(new TextLayout(text, new Vec2(0, 0), true), titleKey));
        row.addChild(label);

        moveRows.add(row);
        moveRowBgs.add(background);
        moveList.getContent().addChild(row);
        moveList.setContentHeight(moveRows.size() * MOVE_ROW_HEIGHT);
    }

    /** 棋谱列表唯一的回调: 算出点到了第几行, 再决定"选中 / 播音效 / 回档" */
    private void onMoveListMouse(MouseAction action)
    {
        MouseActionType type = action.action();
        int index = moveRowAt(action.localY());
        if (type == MouseActionType.NONE || type == MouseActionType.EXIT)
        {
            setHoveredMoveRow(type == MouseActionType.NONE ? index : -1);
            return;
        }
        if (index < 0)
        {
            return;
        }
        if (type == MouseActionType.LEFT_PRESS)
        {
            selectMoveRow(index);
        }
        else if (type == MouseActionType.CLICK)
        {
            SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CLICK);
        }
        else if (type == MouseActionType.DOUBLE_CLICK)
        {
            rewindTo(index);
        }
    }

    /** 视口局部 Y 直接换算成行号: 内容容器被整体上移了 offset, 所以要加回来。
     *  <p>用 {@code localY} 而不是世界 Y —— 视口挂在 notationCard 上, 拿世界 Y 减自身
     *  position 会漏掉 36px 的卡片偏移, 行号整体错位。 */
    private int moveRowAt(double viewportY)
    {
        double contentY = viewportY + moveList.getScrollOffset();
        int index = (int) Math.floor(contentY / MOVE_ROW_HEIGHT);
        return index >= 0 && index < moveRows.size() ? index : -1;
    }

    private void selectMoveRow(int index)
    {
        int previous = selectedMoveRow;
        selectedMoveRow = index;
        refreshMoveRow(previous);
        refreshMoveRow(index);
    }

    private void clearMoveRowSelection()
    {
        selectMoveRow(-1);
    }

    private void setHoveredMoveRow(int index)
    {
        if (hoveredMoveRow == index)
        {
            return;
        }
        int previous = hoveredMoveRow;
        hoveredMoveRow = index;
        refreshMoveRow(previous);
        refreshMoveRow(index);
    }

    private void refreshMoveRow(int index)
    {
        if (index < 0 || index >= moveRowBgs.size())
        {
            return;
        }
        Node background = moveRowBgs.get(index);
        background.clearElements();
        if (index == selectedMoveRow)
        {
            background.addElement(new ShapeElement(new Rectangle(0, 0, 180, MOVE_ROW_HEIGHT), 29));
        }
        else if (index == hoveredMoveRow)
        {
            background.addElement(new ShapeElement(new Rectangle(0, 0, 180, MOVE_ROW_HEIGHT), 28));
        }
    }

    private static int[][] copyBoard(int[][] source)
    {
        int[][] copy = new int[10][9];
        for (int r = 0; r < 10; r++)
        {
            System.arraycopy(source[r], 0, copy[r], 0, 9);
        }
        return copy;
    }

    private static int pieceIdAt(int r, int c)
    {
        switch (r)
        {
            case 0: return 17 + c;
            case 2: return c == 1 ? 26 : 27;
            case 3: return 28 + c / 2;
            case 6: return 12 + c / 2;
            case 7: return c == 1 ? 10 : 11;
            case 9: return 1 + c;
            default: return 0;
        }
    }
}
