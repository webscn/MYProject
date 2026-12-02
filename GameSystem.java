import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
public class GameSystem
{
    static GameSystem gameSystem = null;
    private GameSystem()
    {
        SoundPlayer.getInstance().warmUp();
        buildScenes();
    }
    public static GameSystem getInstance()
    {
        return gameSystem;
    }
    public static void initial()
    {
        if (gameSystem != null)
        {
            return;
        }
        gameSystem = new GameSystem();
    }

    public static final String SCENE_MENU = "menu";
    public static final String SCENE_GAME = "game";
    public static final String SCENE_LOGIN = "login";
    public static final String SCENE_SAVE = "save";
    private String currentUser = null;
    private Node sceneRoot;
    private final Node overlayRoot = new Node();
    private final Map<String, Scene> scenes = new HashMap<>();
    private Scene currentScene = null;
    private boolean switching = false;
    private Focusable presentFocused = null;
        public Node getRoot()
        {
            return sceneRoot;
        }

        public void switchScene(String name, FadeTransition transition)
        {
            Scene next = scenes.get(name);
            if (next == null || switching || (currentScene != null && currentScene.getName().equals(name)))
            {
                return;
            }
            switching = true;
            Router.getInstance().setFocused(null);
            Router.getInstance().reset();
            if (transition == null)
            {
                applyScene(next);
                switching = false;
                return;
            }
            overlayRoot.addAnimation(
                    transition.setSwap(() -> applyScene(next))
                            .setOnFinish(() -> switching = false));
        }
        private void applyScene(Scene next)
        {
            if (currentScene != null)
            {
                currentScene.exit();
            }
            currentScene = next;
            sceneRoot = next.getRoot();
            next.enter();
        }

    private Node root;
    private BoardNode boardNode;
    private int[][] boardData = new int[10][9];
    private List<HintNode> hintNodes = new ArrayList<>();
    private BoardState boardState = new BoardState();
    private Map<Integer, PieceNode> pieceMap = new HashMap<>();
    private ListNode saveList;
    private int currentSlot = 0;
    private final List<Integer> saveSlots = new ArrayList<>();
    private ListNode moveList;
    private final List<MoveRecord> history = new ArrayList<>();
    private boolean gameOver = false;
    private Node resultLayer;
    private Node resultText;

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
    private static final char[] RED_CHARS = "車馬相仕帥仕相馬車炮炮兵兵兵兵兵".toCharArray();
    private static final char[] BLACK_CHARS = "車馬象士將士象馬車炮炮卒卒卒卒卒".toCharArray();
    private void buildScenes()
    {
        buildGameScene();
        buildMenuScene();
        buildLoginScene();
        buildSaveScene();
        currentScene = scenes.get(SCENE_MENU);
        sceneRoot = currentScene.getRoot();
    }
    private void buildGameScene()
    {
        Scene game = new Scene(SCENE_GAME);
        scenes.put(SCENE_GAME, game);
        root = game.getRoot();
        DeskNode desk = new DeskNode(830, 700);
        root.addChildren(desk);
        desk.addReacton(action ->
        {
            if (action.action() == MouseActionType.LRELEASE)
            {
                Router.getInstance().setFocused(null);
            }
        });
        boardNode = new BoardNode();
        desk.addChildren(boardNode);
        resultLayer = new Node();
        resultLayer.setSize(boardNode.getSize());
        resultLayer.setPosition(boardNode.getPosition());
        resultLayer.addElement(new ShapeElement(Ui.rounded((int) boardNode.getSize().x(),
                (int) boardNode.getSize().y()), 21));

        Node resultPlate = new Node();
        resultPlate.setSize(new Pair(0, 0));
        resultPlate.setPosition(new Pair(resultLayer.getSize().x() / 2.0 - 160, resultLayer.getSize().y() / 2.0 - 40));
        resultPlate.addElement(new ShapeElement(Ui.rounded(320, 80), 4));
        addCardBorder(resultPlate, 320, 80);
        resultLayer.addChildren(resultPlate);
        resultText = new Node();
        resultText.setSize(new Pair(0, 0));
        resultText.setPosition(new Pair(resultLayer.getSize().x() / 2.0, resultLayer.getSize().y() / 2.0));
        resultLayer.addChildren(resultText);
        resultLayer.setExist(false);
        root.addChildren(resultLayer);
        resetGame();
        boardNode.addReacton(action ->
        {
            if (action.action() == MouseActionType.LPRESS)
            {
                Pair p = action.position().sub(new Pair(BoardNode.PAD, BoardNode.PAD));
                Pair cell = boardNode.pointToCell(p);
                if (cell == null)
                {
                    Router.getInstance().setFocused(null);
                    return;
                }
                moveJudge((int) cell.y(), (int) cell.x());
            }
        });
        Router.getInstance().addFocusReaction(focus ->
        {
            if (presentFocused != null)
            {
                presentFocused.setUnfocused();
            }
            presentFocused = focus;
            if (focus != null)
            {
                focus.setFocused();
            }
            clearHints();
            if (focus instanceof PieceNode piece)
            {
                int[] cell = cellOf(piece.getPosition());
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
                        HintNode hint = new HintNode();
                        hint.setPosition(new Pair(BoardNode.PAD + (int) BoardNode.gridX(tc) - d / 2, BoardNode.PAD + (int) BoardNode.gridY(tr) - d / 2));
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
                        root.addChildren(hint);
                        hintNodes.add(hint);
                        double dist = Math.hypot(tc - fc, tr - fr);
                        long delay = Math.round(dist * 3);
                        long total = delay + 8;
                        hint.setVisualAlphaMul(0);
                        hint.addAnimation(new Tween(hint::getVisualAlphaMul, hint::setVisualAlphaMul, 1, total)
                                .by(t ->
                                {
                                    double start = delay / (double) total;
                                    double x = (t - start) / (1 - start);
                                    return x <= 0 ? 0 : Easing.EASE_OUT_QUAD.apply(x >= 1 ? 1 : x);
                                }));
                    }
                }
            }
        });

        Node notationCard = new Node();
        notationCard.setSize(new Pair(200, 560));
        notationCard.setPosition(new Pair(608, 36));
        notationCard.addElement(new ShapeElement(Ui.rounded(200, 560), 21));
        addCardBorder(notationCard, 200, 560);
        root.addChildren(notationCard);
        Ui.label(notationCard, "棋 谱", 100, 30, 16);
        moveList = new ListNode(180, 490, 26);
        moveList.setPosition(new Pair(10, 56));
        moveList.setOnRowClick(index -> SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CLICK));
        moveList.setOnRowOpen(this::rewindTo);
        notationCard.addChildren(moveList);
        Button menuBtn = new Button();
        menuBtn.setSize(new Pair(120, 40));
        menuBtn.setPosition(new Pair(648, 610));
        menuBtn.setNeedPaintWithClip(true);
        menuBtn.setClip();
        menuBtn.setSubElement
        (
            new ShapeElement(Ui.rounded(120, 40), 1),
            new ShapeElement(Ui.rounded(120, 40), 3),
            new ShapeElement(Ui.rounded(120, 40), 2)
        );
        Ui.pressScale(menuBtn, 120, 40);
        menuBtn.addReacton(action ->
        {
            if (action.action() == MouseActionType.CLICK)
            {
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CLICK);
                game.requestExit();
            }
        });
        root.addChildren(menuBtn);
        Ui.label(menuBtn, "返回菜单", 60, 20, 15);
        game.setExitRequest(() -> switchScene(SCENE_MENU, new FadeTransition(12, 2, 12)));
        game.setReset(this::resetGame);
        game.setOnExit(() ->
        {
            saveSnapshot();
            clearHints();
        });
    }


    private TextBoxNode addTextBox(Node parent, int x, int y, int w, int h)
    {
        TextBoxNode box = new TextBoxNode();
        box.setSize(new Pair(w, h));
        box.setPosition(new Pair(x, y));
        box.setNeedPaintWithClip(true);
        box.setClip();
        box.setSubElement
        (
            new ShapeElement(Ui.rounded(w, h), 22),
            new ShapeElement(Ui.rounded(w, h), 22),
            new ShapeElement(Ui.rounded(w, h), 23),
            new ShapeElement(Ui.rounded(w, h), 22),
            new ShapeElement(Ui.rounded(w, h), 23)
        );
        box.addReacton(action ->
        {
            if (action.action() == MouseActionType.LPRESS)
            {
                Router.getInstance().setFocused(box);
            }
        });
        parent.addChildren(box);
        return box;
    }

    private static final long UI_FADE = 70;

    private Node addBackdrop(Node root)
    {
        DeskNode backdrop = new DeskNode(830, 700);
        backdrop.addReacton(action ->
        {
            if (action.action() == MouseActionType.LRELEASE)
            {
                Router.getInstance().setFocused(null);
            }
        });
        root.addChildren(backdrop);
        return backdrop;
    }

    private void addCardBorder(Node card, int w, int h)
    {
        card.addElement(new LineElement(0.5, 0.5, w - 0.5, 0.5, 19, 1f, 0.30f));
        card.addElement(new LineElement(0.5, 0.5, 0.5, h - 0.5, 19, 1f, 0.30f));
        card.addElement(new LineElement(w - 0.5, 0.5, w - 0.5, h - 0.5, 19, 1f, 0.30f));
        card.addElement(new LineElement(0.5, h - 0.5, w - 0.5, h - 0.5, 19, 1f, 0.30f));
    }

    private void fadeIn(Node parent, double staggerRatio)
    {
        List<Node> children = parent.getChildren();
        int count = children.size();
        for (int i = 0; i < count; i++)
        {
            Node child = children.get(i);
            child.removeAnimation(Tween.class);
            child.setVisualAlphaMul(0);
            final double delay = count <= 1 ? 0 : staggerRatio * i / (count - 1);
            Tween tween = new Tween(child::getVisualAlphaMul, child::setVisualAlphaMul, 1, UI_FADE);
            child.addAnimation(tween.by(t -> t <= delay ? 0 : Easing.EASE_IN_OUT_CUBIC.apply((t - delay) / (1 - delay))));
        }
    }

    private void fadeInScene(Node root, Node card)
    {
        fadeIn(root, 0.0);
        fadeIn(card, 0.55);
    }
    private void buildMenuScene()
    {
        Scene menu = new Scene(SCENE_MENU);
        scenes.put(SCENE_MENU, menu);
        Node menuRoot = menu.getRoot();
        addBackdrop(menuRoot);

        Node card = new Node();
        card.setSize(new Pair(420, 400));
        card.setPosition(new Pair(205, 140));
        card.addElement(new ShapeElement(new Rectangle(0, 0, 420, 400), 21));
        addCardBorder(card, 420, 400);
        menuRoot.addChildren(card);

        Ui.label(card, "中 国 象 棋", 210, 66, 16);
        Ui.button(card, "开始游戏", 60, 110, 300, 48, () -> switchScene(SCENE_SAVE, new FadeTransition(12, 2, 12)));
        Ui.button(card, "登 录", 60, 172, 300, 48, () -> switchScene(SCENE_LOGIN, new FadeTransition(12, 2, 12)));
        Ui.button(card, "退出游戏", 60, 234, 300, 48, () -> System.exit(0));
        menu.setOnEnter(() -> fadeInScene(menuRoot, card));
    }
    private void buildLoginScene()
    {
        Scene login = new Scene(SCENE_LOGIN);
        scenes.put(SCENE_LOGIN, login);
        Node loginRoot = login.getRoot();
        addBackdrop(loginRoot);

        Node card = new Node();
        card.setSize(new Pair(400, 380));
        card.setPosition(new Pair(215, 150));
        card.addElement(new ShapeElement(new Rectangle(0, 0, 400, 380), 21));
        addCardBorder(card, 400, 380);
        loginRoot.addChildren(card);

        Ui.label(card, "登 录", 200, 60, 16);
        Ui.label(card, "账号", 72, 110, 10);
        TextBoxNode accountBox = addTextBox(card, 40, 124, 320, 40);
        Ui.label(card, "密码", 72, 204, 10);
        TextBoxNode passwordBox = addTextBox(card, 40, 218, 320, 40);
        Ui.button(card, "确 认", 40, 286, 140, 44, () ->
        {
            String account = accountBox.getInputText().trim();
            if (account.isEmpty() || passwordBox.getInputText().isEmpty())
            {
                Router.getInstance().setFocused(accountBox);
                return;
            }
            currentUser = account;
            switchScene(SCENE_MENU, new FadeTransition(12, 2, 12));
        });
        Ui.button(card, "返 回", 220, 286, 140, 44, () -> switchScene(SCENE_MENU, new FadeTransition(12, 2, 12)));
        login.setOnEnter(() -> fadeInScene(loginRoot, card));
    }
    private void buildSaveScene()
    {
        Scene save = new Scene(SCENE_SAVE);
        scenes.put(SCENE_SAVE, save);
        Node saveRoot = save.getRoot();
        addBackdrop(saveRoot);

        Node card = new Node();
        card.setSize(new Pair(400, 460));
        card.setPosition(new Pair(215, 120));
        card.addElement(new ShapeElement(new Rectangle(0, 0, 400, 460), 21));
        addCardBorder(card, 400, 460);
        saveRoot.addChildren(card);

        Ui.label(card, "存 档", 200, 56, 16);
        saveList = new ListNode(320, 5);
        saveList.setPosition(new Pair(40, 96));
        saveList.setOnRowClick(index -> SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CLICK));
        saveList.setOnRowOpen(this::onSaveRowOpen);
        saveList.setOnRowDelete(this::onSaveRowDelete);
        card.addChildren(saveList);
        Ui.button(card, "返 回", 150, 400, 100, 40, () -> switchScene(SCENE_MENU, new FadeTransition(12, 2, 12)));
        save.setOnEnter(() ->
        {
            refreshSaveList();
            fadeInScene(saveRoot, card);
        });
    }
    public void update()
    {
        if (currentScene != null)
        {
            currentScene.getRoot().update();
        }
        overlayRoot.update();
    }
    public void paint(Graphics2D g)
    {
        if (currentScene != null)
        {
            currentScene.getRoot().paint(g);
        }
        overlayRoot.paint(g);
    }

    private int[] cellOf(Pair p)
    {
        int r = (int) Math.round((p.y() - BoardNode.PAD - BoardNode.MARGIN + 26) / (double) BoardNode.CELL);
        int c = (int) Math.round((p.x() - BoardNode.PAD - BoardNode.MARGIN + 26) / (double) BoardNode.CELL);
        return new int[]{r, c};
    }

    private void moveJudge(int tr, int tc)
    {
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
        BoardState.Outcome outcome = boardState.click(tr, tc);
        if (outcome == BoardState.Outcome.MOVED || outcome == BoardState.Outcome.CAPTURED)
        {
            if (Rules.isChecked(boardData, moverRed))
            {
                int moverRow = boardState.getFromRow();
                int moverCol = boardState.getFromCol();
                boardState.revert(before, moverRed);
                boardState.click(moverRow, moverCol);
                Router.getInstance().setFocused(pieceMap.get(boardData[moverRow][moverCol]));
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_SELECT);
                return;
            }
        }
        switch (outcome)
        {
            case SELECTED:
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_SELECT);
                Router.getInstance().setFocused(pieceMap.get(boardState.getBoard()[tr][tc]));
                break;
            case MOVED:
            case CAPTURED:
                if (boardState.getCapturedId() != 0)
                {
                    SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CAPTURE);
                    PieceNode victim = pieceMap.remove(boardState.getCapturedId());
                    victim.addAnimation(new Tween(victim::getVisualAlphaMul, victim::setVisualAlphaMul, 0, 5).by(Easing.EASE_OUT_QUAD));
                    victim.addAnimation(new Countdown(5, () -> victim.setExist(false)));
                }
                else
                {
                    SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_MOVE);
                }
                pieceMap.get(boardState.getBoard()[boardState.getToRow()][boardState.getToCol()]).moveTo(boardState.getToRow(), boardState.getToCol());
                recordMove(before, boardState.getFromRow(), boardState.getFromCol(), boardState.getToRow(), boardState.getToCol(), boardState.getCapturedId() != 0);
                Router.getInstance().setFocused(null);
                checkGameEnd();
                break;
            case DESELECTED:
                Router.getInstance().setFocused(null);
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
        Router.getInstance().setFocused(null);
        clearHints();
        resultText.clearElement();
        resultText.addElement(new TextElement(new TextShape(text, new Pair(0, 0)), 0));
        root.removeChildren(resultLayer);
        root.addChildren(resultLayer);
        resultLayer.setExist(true);
        resultLayer.setVisualAlphaMul(0);
        resultLayer.addAnimation(new Tween(resultLayer::getVisualAlphaMul, resultLayer::setVisualAlphaMul, 1, 15)
                .by(Easing.EASE_OUT_QUAD));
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
                    board[r][c] = pieceId(r, c);
                }
            }
        }
        return board;
    }

    static String charOf(int id)
    {
        return String.valueOf(id < 17 ? RED_CHARS[(id - 1) % 16] : BLACK_CHARS[(id - 17) % 16]);
    }

    private void clearPieces()
    {
        for (Node child : new ArrayList<>(root.getChildren()))
        {
            if (child instanceof PieceNode piece)
            {
                piece.clearAnimations();
                piece.alignVisualTree();
                piece.setExist(false);
                root.removeChildren(piece);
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
            resultLayer.setExist(false);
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
                PieceNode piece = new PieceNode(charOf(id), id < 17);
                piece.setPosition(new Pair(BoardNode.PAD + (int) BoardNode.gridX(c) - 26, BoardNode.PAD + (int) BoardNode.gridY(r) - 26));
                pieceMap.put(id, piece);
                root.addChildren(piece);
                attachPieceReaction(piece);
            }
        }
        boardState.setup(boardData, redTurn);
        Router.getInstance().reset();
    }

    private void attachPieceReaction(PieceNode piece)
    {
        piece.addReacton(action ->
        {
            if (action.action() == MouseActionType.LPRESS)
            {
                int[] cell = cellOf(piece.getPosition());
                moveJudge(cell[0], cell[1]);
                piece.removeAnimation(Tween.class);
                piece.addAnimation(new Tween(piece::getVisualScaleMul, piece::setVisualScaleMul, 0.85, 20).by(Easing.EASE_OUT_ELASTIC));
            }
            else if (action.action() == MouseActionType.ENTER)
            {
                piece.removeAnimation(Tween.class);
                piece.addAnimation(new Tween(piece::getVisualScaleMul, piece::setVisualScaleMul, 1.08, 10).by(Easing.EASE_OUT_QUAD));
            }
            else if (action.action() == MouseActionType.LRELEASE)
            {
                piece.removeAnimation(Tween.class);
                piece.addAnimation(new Tween(piece::getVisualScaleMul, piece::setVisualScaleMul, 1, 20).by(Easing.EASE_OUT_ELASTIC));
            }
            else if (action.action() == MouseActionType.EXIT)
            {
                piece.removeAnimation(Tween.class);
                piece.addAnimation(new Tween(piece::getVisualScaleMul, piece::setVisualScaleMul, 1, 20).by(Easing.EASE_OUT_ELASTIC));
            }
        });
    }

    private void clearHints()
    {
        for (HintNode hint : hintNodes)
        {
            root.removeChildren(hint);
        }
        hintNodes.clear();
    }

    private void resetGame()
    {
        Router.getInstance().setFocused(null);
        presentFocused = null;
        clearHints();
        placePieces(openingBoard(), true);
    }

    private void startNewGame()
    {
        resetGame();
        currentSlot = SaveManager.nextFreeSlot();
        saveSnapshot();
        refreshSaveList();
        switchScene(SCENE_GAME, new FadeTransition(12, 2, 12));
    }

    private void enterSavedGame(int slot)
    {
        SaveManager.Snapshot snapshot = SaveManager.load(slot);
        if (snapshot == null)
        {
            return;
        }
        Router.getInstance().setFocused(null);
        presentFocused = null;
        clearHints();
        currentSlot = slot;
        placePieces(snapshot.board(), snapshot.redTurn());
        history.clear();
        history.addAll(snapshot.history());
        rebuildMoveList();
        switchScene(SCENE_GAME, new FadeTransition(12, 2, 12));
    }

    private void saveSnapshot()
    {
        if (currentSlot <= 0)
        {
            return;
        }
        int[][] copy = new int[10][9];
        for (int r = 0; r < 10; r++)
        {
            System.arraycopy(boardData[r], 0, copy[r], 0, 9);
        }
        SaveManager.save(currentSlot, new SaveManager.Snapshot(copy, boardState.isRedTurn(), currentUser, System.currentTimeMillis(), new ArrayList<>(history)));
    }

    private void refreshSaveList()
    {
        Router.getInstance().setFocused(null);
        saveList.clearRows();
        saveSlots.clear();
        saveList.addRow("＋ 新游戏", "新建一档空槽位");
        for (int slot : SaveManager.slots(currentUser))
        {
            SaveManager.Snapshot snapshot = SaveManager.load(slot);
            if (snapshot == null)
            {
                continue;
            }
            saveSlots.add(slot);
            saveList.addRow("存档 " + slot + " · " + (snapshot.redTurn() ? "红先" : "黑先"), SaveManager.describeTime(snapshot.savedAt()) + " · 第 " + snapshot.history().size() + " 手");
        }
        int row = saveSlots.indexOf(currentSlot);
        if (row >= 0)
        {
            saveList.select(row + 1);
        }
    }

    private void onSaveRowOpen(int index)
    {
        if (index <= 0)
        {
            startNewGame();
            return;
        }
        enterSavedGame(saveSlots.get(index - 1));
    }

    private void onSaveRowDelete(int index)
    {
        if (index <= 0 || index - 1 >= saveSlots.size())
        {
            return;
        }
        int slot = saveSlots.get(index - 1);
        if (!SaveManager.delete(slot))
        {
            return;
        }
        if (currentSlot == slot)
        {
            currentSlot = 0;
        }
        refreshSaveList();
    }

    private void recordMove(int[][] before, int fromRow, int fromCol, int toRow, int toCol, boolean capture)
    {
        MoveRecord record = MoveRecord.of(before, fromRow, fromCol, toRow, toCol, capture, copyBoard(boardData), boardState.isRedTurn());
        history.add(record);
        if (moveList == null)
        {
            return;
        }
        int index = history.size() - 1;
        moveList.addRow("第 " + (index + 1) + " 手  " + record.text(), null, record.red() ? 26 : 27);
        moveList.ensureVisible(index);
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
        Router.getInstance().setFocused(null);
        presentFocused = null;
        clearHints();
        placePieces(before, redTurn);
        rebuildMoveList();
        saveSnapshot();
    }

    private void rebuildMoveList()
    {
        if (moveList == null)
        {
            return;
        }
        moveList.clearRows();
        for (int i = 0; i < history.size(); i++)
        {
            MoveRecord record = history.get(i);
            moveList.addRow("第 " + (i + 1) + " 手  " + record.text(), null, record.red() ? 26 : 27);
        }
        if (!history.isEmpty())
        {
            moveList.ensureVisible(history.size() - 1);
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

    private static int pieceId(int r, int c)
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
