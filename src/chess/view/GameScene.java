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
import chess.Rules;
import chess.ai.AiController;
import chess.ai.AiPlayer;
import chess.ai.AiPlayer.PastPosition;
import chess.ai.uci.Engine;
import chess.ai.uci.PikafishEngine;
import chess.net.NetApi;
import framework.Animation;
import framework.Clickable;
import framework.DelayedAction;
import framework.EasingCurve;
import framework.Element;
import framework.Focusable;
import framework.GameConstants;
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
import framework.fx.CircleReveal;
import framework.fx.CounterRoll;
import framework.fx.ErrorShake;
import framework.fx.Toast;
import framework.fx.WipeTransition;
import framework.fx.ScatterBurst;
import framework.ThemePalette;
import framework.GlassTheme;
import framework.widget.GlassElement;
import framework.widget.ShapeElement;
import framework.widget.TextElement;
import framework.widget.TextLayout;
import framework.ListRowNode;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Stroke;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;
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
    private Node counterHost;
    private CounterRoll moveCounter;
    private int counterValue;
    private static final int MOVE_ROW_HEIGHT = 26;
    private static final long BOARD_FADE_FRAMES = 60;

    private ScrollView moveList;
    private final List<ListRowNode> moveRows = new ArrayList<>();
    private final List<MoveRecord> history = new ArrayList<>();
    private boolean gameOver = false;
    private Focusable presentFocused = null;

    // ---- 胜率曲线（原 WinRateChart，已并入本场景）----
    private static final double PAD_LEFT = 68;
    private static final double PAD_RIGHT = 34;
    private static final double PAD_TOP = 92;
    private static final double PAD_BOTTOM = 66;
    private static final Color RED_LINE = new Color(0xFF, 0x6B, 0x6B);
    private static final Color BLUE_LINE = new Color(0x8F, 0xB6, 0xFF);

    /** 图表根节点：Node 本身不实现 Clickable，故用子类补上 getReactions()。 */
    private static final class ChartLayer extends Node implements Clickable
    {
        private final List<Consumer<MouseAction>> reactions = new ArrayList<>();

        @Override
        public List<Consumer<MouseAction>> getReactions()
        {
            return reactions;
        }
    }

    private ChartLayer chartLayer;
    private final ExecutorService chartExecutor = Executors.newSingleThreadExecutor(task ->
    {
        Thread thread = new Thread(task, "winrate-eval");
        thread.setDaemon(true);
        return thread;
    });
    private final List<Integer> chartValues = new ArrayList<>();
    private final List<int[][]> chartPositions = new ArrayList<>();
    private final List<Boolean> chartRedTurns = new ArrayList<>();
    private final List<PastPosition> chartPast = new ArrayList<>();
    private final List<String> chartMoveTexts = new ArrayList<>();
    private Engine chartEvaluator;
    private long chartRunId;
    private int chartTotal;
    private double chartReveal;
    private int chartHoverPly = -1;
    private String chartWinner = "";

    private final AiController ai;
    /** 引擎工厂：落子与胜率曲线共用；游戏系统改这一处即可切换引擎实现。 */
    private Supplier<Engine> engineFactory = PikafishEngine::new;

    private final NetApi net = NetApi.getInstance();
    private boolean netMode;
    private boolean netHost;
    private boolean applyingRemote;

    /** 切换 AI 引擎实现（落子与胜率评估同时生效）。 */
    public void setEngineFactory(Supplier<Engine> factory)
    {
        engineFactory = factory != null ? factory : PikafishEngine::new;
        ai.setEngineFactory(engineFactory);
    }

    public GameScene(SceneManager scenes, SaveSession saves)
    {
        this.scenes = scenes;
        this.saves = saves;
        this.scene = new Scene(NAME);
        this.ai = new AiController(new AiController.Context()
        {
            @Override
            public int[][] board()
            {
                return boardState.snapshot();
            }

            @Override
            public boolean redTurn()
            {
                return boardState.isRedTurn();
            }
            @Override
            public List<AiPlayer.PastPosition> past()
            {
                List<AiPlayer.PastPosition> result = new ArrayList<>(history.size());
                for (MoveRecord record : history)
                {
                    result.add(new AiPlayer.PastPosition(record.board(), record.redTurnAfter()));
                }
                return result;
            }
            @Override
            public boolean gameOver()
            {
                return gameOver;
            }

            @Override
            public boolean applyMove(int[] move)
            {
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
                return history.size() != before;
            }
        });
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
        TableSurfaceNode desk = new TableSurfaceNode(1080, 880);
        root.addChild(desk);
        desk.addAnimation(new framework.fx.MeshBlobs());
        // desk.addAnimation(new framework.fx.NoiseTexture(830, 700, 420, GlassTheme.TEXT));
        desk.addMouseReaction(action ->
        {
            if (action.action() == MouseActionType.LEFT_RELEASE)
            {
                InputRouter.getInstance().setFocused(null);
            }
        });
        boardNode = new ChessBoardNode();
        desk.addChild(boardNode);
        // 胜率曲线：与棋盘同尺寸/位置，对局结束时原位覆盖显示。
        chartLayer = new ChartLayer();
        chartLayer.setSize(boardNode.getSize());
        chartLayer.setPosition(boardNode.getPosition());
        chartLayer.setHitTestEnabled(true);
        chartLayer.addElement(this::paintChart);
        chartLayer.addMouseReaction(this::onChartMouse);
        chartLayer.setVisible(false);
        root.addChild(chartLayer);
        reset();
        boardNode.addMouseReaction(action ->
        {
            if (action.action() == MouseActionType.LEFT_PRESS)
            {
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
        notationCard.setPosition(new Vec2(732, 125));
        notationCard.addElement(new GlassElement(200, 630, GlassTheme.RADIUS_OUTER));
        root.addChild(notationCard);
        moveList = new ScrollView(180, 490, MOVE_ROW_HEIGHT / 2.0);
        moveList.setPosition(new Vec2(10, 56));
        moveList.addMouseReaction(this::onMoveListMouse);
        notationCard.addChild(moveList);
        UiFactory.createGlassButton(notationCard, "返回菜单", 40, 570, 120, 40, 10, scene::requestExit);
        scene.setExitRequest(() -> scenes.switchTo(MenuScene.NAME, new CircleReveal(GameConstants.SCENE_TRANSITION_OUT_FRAMES, GameConstants.SCENE_TRANSITION_IN_FRAMES, GlassTheme.BLACK)));
        scene.setOnReset(this::reset);
        scene.setOnExit(this::onExitSnapshot);

        Node networkNode = new Node();
        Animation poller = new Animation()
        {
            @Override
            protected void onFrame(int frameIndex)
            {
                pollNet();
            }
        };
        poller.setEndByFrame(Integer.MAX_VALUE);
        networkNode.addAnimation(poller);
        root.addChild(networkNode);
    }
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
                        int d = capture ? GameConstants.HINT_CAPTURE_DIAMETER : GameConstants.HINT_MOVE_DIAMETER;
                        MoveHintNode hint = new MoveHintNode();
                        hint.setPosition(new Vec2((int) ChessBoardNode.cellCenterX(tc) - d / 2, (int) ChessBoardNode.cellCenterY(tr) - d / 2));
                        if (capture)
                        {
                            Area ring = new Area(new Ellipse2D.Double(0, 0, d, d));
                            int inset = GameConstants.HINT_CAPTURE_INNER_INSET;
                            ring.subtract(new Area(new Ellipse2D.Double(inset, inset, d - 2 * inset, d - 2 * inset)));
                            hint.addElement(new ShapeElement(ring, GlassTheme.KEY_HINT_CAPTURE));
                        }
                        else
                        {
                            hint.addElement(new ShapeElement(new Ellipse2D.Double(0, 0, d, d), GlassTheme.KEY_HINT_MOVE));
                        }
                        boardNode.addChild(hint);
                        hintNodes.add(hint);
                        double dist = Math.hypot(tc - fc, tr - fr);
                        long delay = Math.round(dist * GameConstants.HINT_PER_CELL_DELAY_FRAMES);
                        long total = delay + GameConstants.HINT_FADE_IN_FRAMES;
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

    public void reset()
    {
        ai.reset();
        InputRouter.getInstance().setFocused(null);
        presentFocused = null;
        clearHints();
        history.clear();
        rebuildMoveList();
        placePieces(openingBoard(), true);
    }
    private void onExitSnapshot()
    {
        if (netMode)
        {
            net.leave();
            netMode = false;
        }
        else
        {
            saves.snapshot(boardState.snapshot(), boardState.isRedTurn(), history, ai.isEnabled());
        }
        clearHints();
    }

    public void startNewGame()
    {
        beginNewGame(false);
    }
    public void startAiGame()
    {
        beginNewGame(true);
    }
    /** Function: 局域网联机入口 —— 房主红方先手、访客黑方后手; 禁用 AI, 走子经 sendMove 互发。 */
    public void startNetGame(boolean asHost)
    {
        netMode = true;
        netHost = asHost;
        applyingRemote = false;
        reset();
        ai.setEnabled(false);
        scenes.switchTo(NAME, new WipeTransition(GameConstants.SCENE_TRANSITION_OUT_FRAMES, GameConstants.SCENE_TRANSITION_IN_FRAMES, GlassTheme.BLACK));
    }
    private void beginNewGame(boolean aiGame)
    {
        netMode = false;
        reset();
        ai.setEnabled(aiGame);
        saves.startNewRecord(boardState.snapshot(), boardState.isRedTurn(), history, ai.isEnabled());
        scenes.switchTo(NAME, new WipeTransition(GameConstants.SCENE_TRANSITION_OUT_FRAMES, GameConstants.SCENE_TRANSITION_IN_FRAMES, GlassTheme.BLACK));
    }
    public void enterFromSave(int slot, SaveSlotStore.Snapshot snapshot)
    {
        netMode = false;
        InputRouter.getInstance().setFocused(null);
        presentFocused = null;
        clearHints();
        saves.useSlot(slot);
        placePieces(snapshot.board(), snapshot.redTurn());
        history.clear();
        history.addAll(snapshot.history());
        rebuildMoveList();
        ai.setEnabled(snapshot.aiGame());
        scenes.switchTo(NAME, new WipeTransition(GameConstants.SCENE_TRANSITION_OUT_FRAMES, GameConstants.SCENE_TRANSITION_IN_FRAMES, GlassTheme.BLACK));
        // 读档的局面可能已经是将死/困毙，和 onPieceMoved 一样必须补一次判负。
        checkGameEnd();
        ai.maybeRun();
    }
    private int[] cellIndexAt(Vec2 p)
    {
        int half = (int) GameConstants.PIECE_CELL_HALF_OFFSET;
        int r = (int) Math.round((p.y() - ChessBoardNode.MARGIN + half) / (double) ChessBoardNode.CELL);
        int c = (int) Math.round((p.x() - ChessBoardNode.MARGIN + half) / (double) ChessBoardNode.CELL);
        return new int[]{r, c};
    }
    private void moveJudge(int tr, int tc)
    {
        if (gameOver)
        {
            return;
        }
        if (netMode && boardState.isRedTurn() != netHost)
        {
            return;
        }
        // AI 执黑: 玩家执红, 轮到黑方时由 AI 落子, 玩家不能动黑方的子(本地双人对局无此限制)。
        if (!netMode && ai.isEnabled() && !boardState.isRedTurn())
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
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_SELECT);
                if (presentFocused instanceof ChessPieceNode rejected)
                {
                    ErrorShake.playOn(rejected);
                }
                Toast.show(scene.getRoot(), "这步会送将", 300, 96, 15);
                break;
            default:
                break;
        }
    }
    private void onPieceMoved(BoardState.MoveEvent move)
    {
        ai.boardChanged();
        ChessPieceNode victim = move.capturedId() != 0 ? pieceMap.remove(move.capturedId()) : null;
        if (victim != null)
        {
            SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CAPTURE);
            victim.addAnimation(new ValueTween(victim::getOpacity, victim::setOpacity, 0, GameConstants.CAPTURE_FADE_FRAMES).by(EasingCurve.EASE_IN_QUAD));
            victim.addAnimation(new ValueTween(victim::getVisualScaleMultiplier, victim::setVisualScaleMultiplier, GameConstants.CAPTURE_SHRINK_SCALE, GameConstants.CAPTURE_FADE_FRAMES).by(EasingCurve.EASE_OUT_QUAD));
            victim.addAnimation(new DelayedAction(GameConstants.CAPTURE_RETIRE_DELAY_FRAMES, () ->
            {
                victim.setVisible(false);
                scatterCapturedPiece(victim);
            }));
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
        if (netMode && !applyingRemote)
        {
            net.sendMove("MOVE " + move.fromRow() + " " + move.fromCol() + " " + move.toRow() + " " + move.toCol());
        }
        InputRouter.getInstance().setFocused(null);
        checkGameEnd();
        ai.maybeRun();
    }
    private void applyRemoteMove(int fr, int fc, int tr, int tc)
    {
        if (!Rules.isLegal(boardState.snapshot(), fr, fc, tr, tc))
        {
            return;
        }
        applyingRemote = true;
        try
        {
            boardState.move(fr, fc, tr, tc);
        }
        finally
        {
            applyingRemote = false;
        }
    }
    private void pollNet()
    {
        if (!netMode)
        {
            return;
        }
        String line;
        while ((line = net.pollReceived()) != null)
        {
            if (line.startsWith("MOVE "))
            {
                String[] parts = line.trim().split("\\s+");
                if (parts.length != 5)
                {
                    continue;
                }
                try
                {
                    int fr = Integer.parseInt(parts[1]);
                    int fc = Integer.parseInt(parts[2]);
                    int tr = Integer.parseInt(parts[3]);
                    int tc = Integer.parseInt(parts[4]);
                    applyRemoteMove(fr, fc, tr, tc);
                }
                catch (NumberFormatException ignored)
                {
                }
            }
            else if (line.equals("DISCONNECTED"))
            {
                // 对方退出后直接回主界面; 保持 netMode=true, 让 onExitSnapshot 走 net.leave() 分支正确拆连。
                scene.requestExit();
            }
        }
    }
    private void scatterCapturedPiece(ChessPieceNode victim)
    {
        if (victim == null)
        {
            return;
        }
        ScatterBurst burst = new ScatterBurst(GameConstants.CAPTURE_SCATTER_RADIUS, GameConstants.CAPTURE_SCATTER_COUNT, victim.getCapturePalette());
        Node host = new Node();
        host.setSize(new Vec2(0, 0));
        host.setHitTestEnabled(false);
        int half = (int) GameConstants.PIECE_CELL_HALF_OFFSET;
        host.setPosition(victim.getPosition().add(new Vec2(half, half)));
        host.addAnimation(burst);
        burst.setOnFinish(() -> boardNode.removeChild(host));
        boardNode.addChild(host);
    }
    private void checkGameEnd()
    {
        BoardLogic.End end = logic.judgeEnd();
        if (end == BoardLogic.End.NONE)
        {
            return;
        }
        String side = boardState.isRedTurn() ? "黑方胜" : "红方胜";
        endGame(side);
    }
    private void endGame(String text)
    {
        gameOver = true;
        InputRouter.getInstance().setFocused(null);
        clearHints();
        boardNode.removeAnimationsOfType(ValueTween.class);
        // 棋盘淡出与图表淡入同时开始: 先启动图表(start 内部会做 180 帧淡入), 再做棋盘淡出。
        startChart(new ArrayList<>(history), openingBoard(), text);
        ValueTween fadeOut = new ValueTween(boardNode::getOpacity, boardNode::setOpacity, 0, BOARD_FADE_FRAMES);
        fadeOut.by(EasingCurve.EASE_IN_CUBIC);
        fadeOut.setOnFinish(() -> boardNode.setVisible(false));
        boardNode.addAnimation(fadeOut);
    }

    // ---- 胜率曲线逻辑（原 WinRateChart，已并入本场景）----

    /** 收集逐手局面并在后台顺序评估；调用方应在棋盘淡出时调用。 */
    private void startChart(List<MoveRecord> history, int[][] opening, String winner)
    {
        long id = ++chartRunId;
        chartWinner = winner;
        chartValues.clear();
        chartPositions.clear();
        chartRedTurns.clear();
        chartPast.clear();
        chartMoveTexts.clear();
        chartPositions.add(opening);
        chartRedTurns.add(true);
        chartMoveTexts.add("开局");
        // 最后一步胜率恒为 50%, 没有信息量 —— 直接跳过, 只画到倒数第二步
        for (int i = 0; i < history.size() - 1; i++)
        {
            MoveRecord record = history.get(i);
            chartPositions.add(record.board());
            chartRedTurns.add(record.redTurnAfter());
            chartPast.add(new PastPosition(record.board(), record.redTurnAfter()));
            chartMoveTexts.add(record.text());
        }
        chartTotal = chartPositions.size();
        chartReveal = 0;
        chartHoverPly = -1;
        chartLayer.setVisible(true);
        chartLayer.removeAnimationsOfType(ValueTween.class);
        // 淡入 —— 与棋盘淡出同时开始, 60 帧 EASE_OUT_QUAD
        chartLayer.setOpacity(0);
        ValueTween fadeIn = new ValueTween(chartLayer::getOpacity, chartLayer::setOpacity, 1, 60);
        fadeIn.by(EasingCurve.EASE_OUT_QUAD);
        chartLayer.addAnimation(fadeIn);

        chartExecutor.execute(() ->
        {
            try
            {
                chartEvaluator = engineFactory.get();
                for (int i = 0; i < chartTotal; i++)
                {
                    if (id != chartRunId)
                    {
                        return;
                    }
                    List<PastPosition> before = i == 0 ? List.of() : chartPast.subList(0, i);
                    int value = chartEvaluator.evaluate(chartPositions.get(i), chartRedTurns.get(i), before);
                    publishChart(id, value);
                    Thread.sleep(120);
                }
            }
            catch (InterruptedException interrupted)
            {
                Thread.currentThread().interrupt();
            }
            catch (Throwable failure)
            {
                // 评估失败时静默收尾: 已发布的点留在图上, 不再显示错误文字。
                failure.printStackTrace();
            }
            finally
            {
                if (chartEvaluator != null)
                {
                    chartEvaluator.close();
                    chartEvaluator = null;
                }
            }
        });
    }

    /** 作废在途评估；棋子复位/离开对局时调用。 */
    private void stopChart()
    {
        chartRunId++;
        chartLayer.setVisible(false);
        chartLayer.removeAnimationsOfType(ValueTween.class);
        chartHoverPly = -1;
    }

    private void publishChart(long id, int value)
    {
        SwingUtilities.invokeLater(() ->
        {
            if (id != chartRunId)
            {
                return;
            }
            chartValues.add(Math.max(0, Math.min(100, value)));
            ValueTween tween = new ValueTween(() -> chartReveal, reveal -> chartReveal = reveal, chartValues.size() - 1, 16);
            tween.by(EasingCurve.EASE_OUT_QUAD);
            chartLayer.addAnimation(tween);
        });
    }

    private void onChartMouse(MouseAction action)
    {
        // 鼠标移动在 InputRouter 里被路由成 NONE/ENTER，点击才是 CLICK/LEFT_RELEASE；
        // hover 只取 NONE/ENTER/EXIT，点击不参与，避免悬停被点击态覆盖。
        MouseActionType type = action.action();
        if (type == MouseActionType.EXIT)
        {
            chartHoverPly = -1;
            return;
        }
        if (type != MouseActionType.NONE && type != MouseActionType.ENTER)
        {
            return;
        }
        double w = chartLayer.getSize().x();
        double span = w - PAD_LEFT - PAD_RIGHT;
        int ply = (int) Math.round((action.localX() - PAD_LEFT) / span * Math.max(1, chartTotal - 1));
        chartHoverPly = ply >= 0 && ply < chartValues.size() ? ply : -1;
    }

    private void paintChart(Graphics2D g)
    {
        double w = chartLayer.getSize().x();
        double h = chartLayer.getSize().y();
        Paint previous = g.getPaint();

        // 磨砂玻璃背景 —— 和其他卡片共用同一套玻璃外壳（低 alpha 填充 + 亮边 + 顶部高光）
        new GlassElement((int) w, (int) h, 28).paintSelf(g);

        g.setFont(ThemePalette.getFont(GlassTheme.KEY_TITLE_TEXT));
        g.setPaint(ThemePalette.getPaint(GlassTheme.KEY_TITLE_TEXT));
        // 标题直接用胜负结果, 如「红方胜」/「黑方胜」
        String title = chartWinner.isEmpty() ? "对局复盘" : chartWinner;
        g.drawString(title, (int) (w / 2 - g.getFontMetrics().stringWidth(title) / 2), 48);

        double left = PAD_LEFT;
        double right = w - PAD_RIGHT;
        double top = PAD_TOP;
        double bottom = h - PAD_BOTTOM;
        g.setFont(ThemePalette.getFont(GlassTheme.KEY_CAPTION_TEXT));
        for (int pct : new int[]{0, 25, 50, 75, 100})
        {
            double y = bottom - (bottom - top) * pct / 100.0;
            g.setPaint(pct == 50 ? new Color(255, 255, 255, 96) : new Color(255, 255, 255, 30));
            g.drawLine((int) left, (int) y, (int) right, (int) y);
            g.setPaint(ThemePalette.getPaint(GlassTheme.KEY_CAPTION_TEXT));
            g.drawString(pct + "%", 14, (int) y + 5);
        }
        if (chartValues.size() >= 2)
        {
            int full = Math.min((int) Math.floor(chartReveal), chartValues.size() - 1);
            double fraction = Math.min(1, chartReveal - full);
            Stroke old = g.getStroke();
            g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 1; i <= full; i++)
            {
                drawChartSegment(g, left, right, top, bottom, i - 1, i);
            }
            if (full + 1 < chartValues.size() && fraction > 0)
            {
                drawChartPartial(g, left, right, top, bottom, full, full + 1, fraction);
            }
            g.setStroke(old);
            for (int i = 0; i <= full; i++)
            {
                double x = chartPointX(left, right, i);
                double y = chartPointY(top, bottom, chartValues.get(i));
                g.setPaint(chartValueColor(chartValues.get(i)));
                g.fillOval((int) (x - 3), (int) (y - 3), 6, 6);
            }
        }

        if (chartHoverPly >= 0 && chartHoverPly < chartValues.size())
        {
            double x = chartPointX(left, right, chartHoverPly);
            double y = chartPointY(top, bottom, chartValues.get(chartHoverPly));
            g.setPaint(chartValueColor(chartValues.get(chartHoverPly)));
            g.fillOval((int) (x - 5), (int) (y - 5), 10, 10);
            g.setPaint(ThemePalette.getPaint(GlassTheme.KEY_TEXT));
            String move = chartHoverPly < chartMoveTexts.size() ? chartMoveTexts.get(chartHoverPly) : "";
            g.drawString("第 " + chartHoverPly + " 手 · " + move + " · 红方胜率 " + chartValues.get(chartHoverPly) + "%",
                    (int) Math.min(x + 10, w - 260), (int) top - 12);
        }

        g.setPaint(previous);
    }

    private double chartPointX(double left, double right, int index)
    {
        return left + (right - left) * index / (double) Math.max(1, chartTotal - 1);
    }

    private double chartPointY(double top, double bottom, int value)
    {
        return bottom - (bottom - top) * value / 100.0;
    }

    private Color chartValueColor(int value)
    {
        return value >= 50 ? RED_LINE : BLUE_LINE;
    }

    private void drawChartSegment(Graphics2D g, double left, double right, double top, double bottom, int from, int to)
    {
        int a = chartValues.get(from);
        int b = chartValues.get(to);
        g.setPaint(chartValueColor((a + b) / 2));
        g.drawLine((int) chartPointX(left, right, from), (int) chartPointY(top, bottom, a),
                (int) chartPointX(left, right, to), (int) chartPointY(top, bottom, b));
    }

    private void drawChartPartial(Graphics2D g, double left, double right, double top, double bottom,
                                  int from, int to, double fraction)
    {
        int a = chartValues.get(from);
        int b = chartValues.get(to);
        double x1 = chartPointX(left, right, from);
        double y1 = chartPointY(top, bottom, a);
        double x2 = chartPointX(left, right, to);
        double y2 = chartPointY(top, bottom, b);
        g.setPaint(chartValueColor((a + b) / 2));
        g.drawLine((int) x1, (int) y1, (int) (x1 + (x2 - x1) * fraction), (int) (y1 + (y2 - y1) * fraction));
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
        for (Node child : new ArrayList<>(boardNode.getChildren()))
        {
            if (child instanceof ChessPieceNode piece)
            {
                piece.clearAnimations();
                piece.resetVisualOverridesRecursively();
                piece.setVisible(false);
                boardNode.removeChild(piece);
            }
        }
        pieceMap.clear();
    }
    private void placePieces(int[][] source, boolean redTurn)
    {
        ai.newBoard();
        gameOver = false;
        boardNode.removeAnimationsOfType(ValueTween.class);
        boardNode.setOpacity(1);
        boardNode.setVisible(true);
        stopChart();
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
                int half = (int) GameConstants.PIECE_CELL_HALF_OFFSET;
                piece.setPosition(new Vec2((int) ChessBoardNode.cellCenterX(c) - half, (int) ChessBoardNode.cellCenterY(r) - half));
                pieceMap.put(id, piece);
                boardNode.addChild(piece);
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
                piece.addAnimation(new ValueTween(piece::getVisualScaleMultiplier, piece::setVisualScaleMultiplier, GameConstants.PIECE_PRESS_SCALE, GameConstants.PIECE_PRESS_SCALE_FRAMES).by(EasingCurve.EASE_OUT_ELASTIC));
            }
            else if (action.action() == MouseActionType.ENTER)
            {
                piece.removeAnimationsOfType(ValueTween.class);
                piece.addAnimation(new ValueTween(piece::getVisualScaleMultiplier, piece::setVisualScaleMultiplier, GameConstants.PIECE_HOVER_SCALE, GameConstants.PIECE_HOVER_SCALE_FRAMES).by(EasingCurve.EASE_OUT_QUAD));
            }
            else if (action.action() == MouseActionType.LEFT_RELEASE)
            {
                piece.removeAnimationsOfType(ValueTween.class);
                piece.addAnimation(new ValueTween(piece::getVisualScaleMultiplier, piece::setVisualScaleMultiplier, 1, GameConstants.PIECE_PRESS_SCALE_FRAMES).by(EasingCurve.EASE_OUT_ELASTIC));
            }
            else if (action.action() == MouseActionType.EXIT)
            {
                piece.removeAnimationsOfType(ValueTween.class);
                piece.addAnimation(new ValueTween(piece::getVisualScaleMultiplier, piece::setVisualScaleMultiplier, 1, GameConstants.PIECE_PRESS_SCALE_FRAMES).by(EasingCurve.EASE_OUT_ELASTIC));
            }
        });
    }

    private void clearHints()
    {
        for (MoveHintNode hint : hintNodes)
        {
            boardNode.removeChild(hint);
        }
        hintNodes.clear();
    }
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
        addMoveRow("第 " + (index + 1) + " 手  " + record.text(), record.red() ? 71 : 70);
        moveList.ensureVisible(index * MOVE_ROW_HEIGHT, (index + 1) * MOVE_ROW_HEIGHT);
        updateMoveCounter(index + 1);
    }
    private void updateMoveCounter(int value)
    {
        if (counterHost == null)
        {
            return;
        }
        int previous = counterValue;
        counterValue = value;
        counterHost.removeAnimationsOfType(CounterRoll.class);
        moveCounter = new CounterRoll("第 " + value + " 手", ThemePalette.getFont(GameConstants.MOVE_COUNTER_FONT_SIZE), 0, 0,
                previous, value, GlassTheme.TEXT_MUTED, GlassTheme.BLUE);
        counterHost.addAnimation(moveCounter);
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
        saves.snapshot(boardState.snapshot(), boardState.isRedTurn(), history, ai.isEnabled());
        // 联机对局: 把"回退到第几手"同步给对方; 本地双人/人机不走网络。
        if (netMode)
        {
            net.sendUndo(index);
        }
        ai.maybeRun();
    }
    private void rebuildMoveList()
    {
        if (moveList == null)
        {
            return;
        }
        moveList.getContent().clearChildren();
        moveRows.clear();
        for (int i = 0; i < history.size(); i++)
        {
            MoveRecord record = history.get(i);
            addMoveRow("第 " + (i + 1) + " 手  " + record.text(), record.red() ? 71 : 70);
        }
        if (!history.isEmpty())
        {
            moveList.ensureVisible((history.size() - 1) * MOVE_ROW_HEIGHT, history.size() * MOVE_ROW_HEIGHT);
        }
    }
    private void addMoveRow(String text, int titleKey)
    {
        int index = moveRows.size();
        ListRowNode row = new ListRowNode(180, MOVE_ROW_HEIGHT);
        row.setPosition(new Vec2(0, index * MOVE_ROW_HEIGHT));

        Node label = new Node();
        label.setPosition(new Vec2(18, MOVE_ROW_HEIGHT / 2.0));
        label.addElement(new TextElement(new TextLayout(text, new Vec2(0, 0), true), titleKey));
        row.addChild(label);

        moveRows.add(row);
        moveList.getContent().addChild(row);
        moveList.setContentHeight(moveRows.size() * MOVE_ROW_HEIGHT);
    }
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
            InputRouter.getInstance().setFocused(moveRows.get(index));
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
    private int moveRowAt(double viewportY)
    {
        double contentY = viewportY + moveList.getScrollOffset();
        int index = (int) Math.floor(contentY / MOVE_ROW_HEIGHT);
        return index >= 0 && index < moveRows.size() ? index : -1;
    }

    private void setHoveredMoveRow(int index)
    {
        for (int i = 0; i < moveRows.size(); i++)
        {
            moveRows.get(i).setHoveredState(i == index);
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
