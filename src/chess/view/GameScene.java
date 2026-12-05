package chess.view;

import chess.ChessBoardNode;
import chess.BoardLogic;
import chess.BoardState;
import chess.TableSurfaceNode;
import chess.MoveHintNode;
import chess.MoveRecord;
import chess.PieceGlyphs;
import chess.ChessPieceNode;
import chess.SaveSlotStore;
import chess.SaveSession;
import chess.ai.AiPlayer;
import chess.ai.PolicyNetwork;
import chess.ai.PositionalEvaluator;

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
import framework.fx.ScatterBurst;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.swing.SwingUtilities;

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
    private final List<MoveHintNode> hintNodes = new ArrayList<>();
    private final BoardState boardState = new BoardState();
    private final BoardLogic logic = new BoardLogic(boardState);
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

    /** AI 执黑、玩家执红; 算棋在后台线程, 落子回 EDT */
    private volatile boolean aiEnabled = false;
    private volatile boolean aiThinking = false;
    private AiPlayer aiPlayer;
    /** 棋盘版本号: 落子/重开/回档时自增, 用来丢弃属于旧局面的 AI 结果。 */
    private long boardVersion;
    /** AI 连续被规则拒绝的次数, 超过上限就放弃本回合, 防止无限重算。 */
    private int aiRejectedStreak;
    /** AI 算棋抛异常的次数, 只允许重试一次; 棋盘变化后归零。 */
    private int aiFailureCount;
    private static final int AI_MAX_REJECTED_STREAK = 2;
    private static final int AI_MAX_FAILURES = 1;
    private final ExecutorService aiExecutor = Executors.newSingleThreadExecutor(task ->
    {
        Thread thread = new Thread(task, "chess-ai");
        thread.setDaemon(true);
        return thread;
    });

    public GameScene(SceneManager scenes, SaveSession saves)
    {
        this.scenes = scenes;
        this.saves = saves;
        this.scene = new Scene(NAME);
        boardState.setOnMove(this::onPieceMoved);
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
        UiAssembly.addRoundedCardBorder(resultPlate, 320, 80);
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
        notationCard.setSize(new Vec2(200, 630));
        notationCard.setPosition(new Vec2(604, 26));
        notationCard.addElement(new ShapeElement(UiFactory.createRoundedRect(200, 630), 21));
        UiAssembly.addRoundedCardBorder(notationCard, 200, 630);
        root.addChild(notationCard);
        UiFactory.createLabel(notationCard, "棋 谱", 100, 30, 16);
        moveList = new ScrollView(180, 490, MOVE_ROW_HEIGHT / 2.0);
        moveList.setPosition(new Vec2(10, 56));
        moveList.addMouseReaction(this::onMoveListMouse);
        notationCard.addChild(moveList);
        Button menuBtn = new Button();
        menuBtn.setSize(new Vec2(120, 40));
        menuBtn.setPosition(new Vec2(40, 570));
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
        notationCard.addChild(menuBtn);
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
                        int targetId = boardState.pieceAt(tr, tc);
                        if (targetId != 0 && (targetId < 17) == (boardState.pieceAt(fr, fc) < 17))
                        {
                            continue;
                        }
                        if (!logic.canMoveFrom(fr, fc, tr, tc))
                        {
                            continue;
                        }
                        boolean capture = targetId != 0;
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
        aiEnabled = false;
        aiThinking = false;
        aiRejectedStreak = 0;
        boardVersion++;
        InputRouter.getInstance().setFocused(null);
        presentFocused = null;
        clearHints();
        history.clear();
        rebuildMoveList();
        placePieces(openingBoard(), true);
    }

    /** 离开对局时: 先存盘, 再清掉提示层 */
    private void onExitSnapshot()
    {
        saves.snapshot(boardState.snapshot(), boardState.isRedTurn(), history, aiEnabled);
        clearHints();
    }

    /** Function: 开/关 AI 对局。AI 执黑, 玩家执红。 */
    public void setAiEnabled(boolean enabled)
    {
        aiEnabled = enabled;
        if (enabled)
        {
            maybeRunAiTurn();
        }
    }

    public boolean isAiEnabled()
    {
        return aiEnabled;
    }

    /**
     * Function: 轮到 AI 且未在思考时, 起一个后台任务算一步。
     *
     * <p>失效场景与对策:
     * <ul>
     *   <li>后台抛异常 → aiThinking 会永远停在 true, 之后再也不算棋。这里 catch 住并复位。</li>
     *   <li>算棋期间棋盘被回档/重开 → 结果属于旧局面, 用 {@link #boardVersion} 丢弃后重算。</li>
     * </ul>
     */
    private void maybeRunAiTurn()
    {
        if (!aiEnabled || aiThinking || gameOver || aiExecutor.isShutdown() || boardState.isRedTurn())
        {
            return;
        }
        final long version = boardVersion;
        final int[][] snapshot = boardState.snapshot();
        List<AiPlayer.PastPosition> past = new ArrayList<>(history.size());
        for (MoveRecord record : history)
        {
            past.add(new AiPlayer.PastPosition(record.board(), record.redTurnAfter()));
        }
        aiThinking = true;
        aiExecutor.execute(() ->
        {
            int[] move;
            try
            {
                move = requireAiPlayer().choose(snapshot, false, past);
            }
            catch (Throwable failure)
            {
                failure.printStackTrace();
                SwingUtilities.invokeLater(() ->
                {
                    aiThinking = false;
                    // 只重试一次: 引擎若在同一局面上稳定抛异常, 立刻重试会变成死循环。
                    if (aiFailureCount++ < AI_MAX_FAILURES)
                    {
                        maybeRunAiTurn();
                    }
                });
                return;
            }
            SwingUtilities.invokeLater(() -> applyAiMove(move, version));
        });
    }

    private AiPlayer requireAiPlayer()
    {
        if (aiPlayer == null)
        {
            aiPlayer = new AiPlayer(new PositionalEvaluator(), loadPolicyNetwork(), 12, 6, 800L);
        }
        return aiPlayer;
    }

    /**
     * Function: 按「D 盘权重目录优先、工作区次之」的顺序找一个可用策略网; 都找不到返回 null。
     *
     * <p>优先级 v2 &gt; v3 &gt; v1: 在 val_mg 的 8000 样本上 v2 的 top1 是 23.19%、平均名次 6.7,
     * v3 是 22.94%、7.0; 根排序节点数 v2 也比 v3 少 (start 567,770 vs 700,829,
     * midgame 149,396 vs 164,936)。两项指标都是 v2 略优, 所以默认用 v2。
     */
    private static PolicyNetwork loadPolicyNetwork()
    {
        String[] candidates =
        {
            "D:/xq_work/checkpoints/policy_v2.bin",
            "D:/xq_work/checkpoints/policy_v3.bin",
            "D:/xq_work/checkpoints/policy_v1.bin",
            "_work/checkpoints/policy_v2.bin",
            "_work/checkpoints/policy_v3.bin",
            "_work/checkpoints/policy_v1.bin"
        };
        String home = System.getProperty("chess.home");
        if (home != null && !home.isEmpty())
        {
            // 打包版把权重放在程序目录下, 优先用随包的那份
            candidates = new String[]{
                home + "/_work/checkpoints/policy_v2.bin",
                home + "/_work/checkpoints/policy_v3.bin",
                home + "/_work/checkpoints/policy_v1.bin",
                "D:/xq_work/checkpoints/policy_v2.bin",
                "D:/xq_work/checkpoints/policy_v3.bin",
                "D:/xq_work/checkpoints/policy_v1.bin",
                "_work/checkpoints/policy_v2.bin",
                "_work/checkpoints/policy_v3.bin",
                "_work/checkpoints/policy_v1.bin"
            };
        }
        for (String candidate : candidates)
        {
            java.io.File file = new java.io.File(candidate);
            if (!file.isFile())
            {
                continue;
            }
            try
            {
                return PolicyNetwork.load(file.getPath());
            }
            catch (java.io.IOException exception)
            {
                // 坏权重不能挡住启动, 继续找下一个候选。
            }
        }
        return null;
    }

    /**
     * Function: 回 EDT 落子; 棋盘已被玩家/存档改过就丢弃这次结果。
     *
     * <p>校验两件事: ①结果是否属于当前局面(版本号); ②规则是否真的接受了这一着。
     * 任一条不满足就重算一次, 避免「AI 想了但棋盘没动」导致之后再也不走。
     */
    private void applyAiMove(int[] move, long version)
    {
        aiThinking = false;
        if (version != boardVersion || !aiEnabled || gameOver)
        {
            maybeRunAiTurn();
            return;
        }
        if (move == null)
        {
            return;
        }
        int before = history.size();
        try
        {
            logic.routeClick(move[0], move[1]);
            logic.routeClick(move[2], move[3]);
        }
        catch (RuntimeException failure)
        {
            failure.printStackTrace();
        }
        if (history.size() != before)
        {
            aiRejectedStreak = 0;
            return;
        }
        if (++aiRejectedStreak <= AI_MAX_REJECTED_STREAK)
        {
            maybeRunAiTurn();
            return;
        }
        aiRejectedStreak = 0;
        System.err.println("AI 的着法连续被规则拒绝, 放弃本回合");
    }

    /** 从存档页点"新游戏": 占空号 + 立刻存一次 + 进对局 */
    public void startNewGame()
    {
        beginNewGame(false);
    }

    /** 从菜单点"人机对战": 占空号 + 开 AI（AI 执黑, 玩家执红）。 */
    public void startAiGame()
    {
        beginNewGame(true);
    }

    /**
     * Function: 新开一局并按入口决定对局模式。
     *
     * <p>{@link #reset()} 会把 aiEnabled 清成 false(避免上一局的 AI 残留到双人局),
     * 所以模式必须在 reset 之后立刻按入口重置, 再落盘, 否则存档会把人机局记成双人局。
     */
    private void beginNewGame(boolean aiGame)
    {
        reset();
        aiEnabled = aiGame;
        saves.startNewRecord(boardState.snapshot(), boardState.isRedTurn(), history, aiEnabled);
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
        setAiEnabled(snapshot.aiGame());
        scenes.switchTo(NAME, new FadeTransition(12, 2, 12));
        maybeRunAiTurn();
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
        switch (logic.routeClick(tr, tc))
        {
            case SELECTED:
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_SELECT);
                InputRouter.getInstance().setFocused(pieceMap.get(boardState.pieceAt(tr, tc)));
                break;
            case DESELECTED:
                InputRouter.getInstance().setFocused(null);
                break;
            case ILLEGAL_MOVE:
                // 会送将的走法: 不落子, 选中态保留(等价于旧版"回滚后重新选中")
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_SELECT);
                break;
            default:
                break;
        }
    }

    /** Function: 走子事件的唯一处理点 —— 播动画、记谱、判终局。 */
    private void onPieceMoved(BoardState.MoveEvent move)
    {
        boardVersion++;
        aiFailureCount = 0;
        ChessPieceNode victim = move.capturedId() != 0 ? pieceMap.remove(move.capturedId()) : null;
        if (victim != null)
        {
            SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CAPTURE);
            victim.addAnimation(new ValueTween(victim::getOpacity, victim::setOpacity, 0, 10).by(EasingCurve.EASE_IN_QUAD));
            victim.addAnimation(new ValueTween(victim::getVisualScaleMultiplier, victim::setVisualScaleMultiplier, 0.40, 10).by(EasingCurve.EASE_OUT_QUAD));
            victim.addAnimation(new DelayedAction(11, () -> retireCapturedPiece(victim)));
        }
        else
        {
            SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_MOVE);
        }
        ChessPieceNode mover = pieceMap.get(move.moverId());
        if (mover != null)
        {
            mover.animateMoveTo(move.toRow(), move.toCol());
        }
        recordMove(move);
        InputRouter.getInstance().setFocused(null);
        checkGameEnd();
        maybeRunAiTurn();
    }

    /**
     * Function: 被吃棋子缩小淡出结束后调用 —— 先隐藏本体, 再在原位炸开粒子。
     * 两者同一帧发生, 视觉上是"缩没了, 同时碎成渣"。
     */
    private void retireCapturedPiece(ChessPieceNode victim)
    {
        victim.setVisible(false);
        scatterCapturedPiece(victim);
    }

    /**
     * Function: 在被吃棋子的位置爆开一团棋子色粒子。
     * 棋子本体已隐藏, 所以爆散挂在 root 上, 不随棋子一起消失。
     */
    private void scatterCapturedPiece(ChessPieceNode victim)
    {
        if (victim == null)
        {
            return;
        }
        ScatterBurst burst = new ScatterBurst(58, 32, victim.getCapturePalette());
        Node host = new Node();
        host.setSize(new Vec2(0, 0));
        host.setHitTestEnabled(false);
        host.setPosition(victim.getPosition().add(new Vec2(26, 26)));
        host.addAnimation(burst);
        burst.setOnFinish(() -> root.removeChild(host));
        root.addChild(host);
    }

    private void checkGameEnd()
    {
        BoardLogic.End end = logic.judgeEnd();
        if (end == BoardLogic.End.NONE)
        {
            return;
        }
        String side = boardState.isRedTurn() ? "黑方胜" : "红方胜";
        endGame(side + (end == BoardLogic.End.CHECKMATE ? " · 将死" : " · 困毙"));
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
    }

    private void placePieces(int[][] source, boolean redTurn)
    {
        boardVersion++;
        aiRejectedStreak = 0;
        aiFailureCount = 0;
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
                ChessPieceNode piece = new ChessPieceNode(PieceGlyphs.glyphOf(id), id < 17);
                piece.setPosition(new Vec2(ChessBoardNode.PAD + (int) ChessBoardNode.cellCenterX(c) - 26, ChessBoardNode.PAD + (int) ChessBoardNode.cellCenterY(r) - 26));
                pieceMap.put(id, piece);
                root.addChild(piece);
                attachPieceReaction(piece);
            }
        }
        boardState.resetWith(source, redTurn);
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

    /** Function: 记谱 —— 数据来自 MoveEvent 自带的前后快照, 视图只负责追加行。 */
    private void recordMove(BoardState.MoveEvent move)
    {
        MoveRecord record = MoveRecord.fromMove(move.before(), move.fromRow(), move.fromCol(), move.toRow(), move.toCol(),
                move.capturedId() != 0, move.after(), boardState.isRedTurn());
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
        saves.snapshot(boardState.snapshot(), boardState.isRedTurn(), history, aiEnabled);
        // 回档可能正好停在黑方回合, 这里必须重新触发, 否则 AI 永远不动。
        maybeRunAiTurn();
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
