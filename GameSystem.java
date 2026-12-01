import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Color;
import java.awt.Font;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
public class GameSystem 
{
    static GameSystem gameSystem = null;
    private GameSystem()
    {
        buildScenes();
    }
    public static GameSystem getInstance()
    {
        return gameSystem;
    }
    public static void initial() // 唯一创建入口, 幂等防重入
    {
        if (gameSystem != null)
        {
            return;
        }
        gameSystem = new GameSystem();
    }
    //-----------------------------------场景---------------------------------------
    public static final String SCENE_MENU = "menu"; // 场景名常量: 只在这一处写死字符串
    public static final String SCENE_GAME = "game";
    public static final String SCENE_LOGIN = "login";
    public static final String SCENE_SAVE = "save";
    private String currentUser = null; // 登录场景写内存: 存档归属/界面上显示用
    private Node sceneRoot; // 当前场景根: Router 只认它, 过渡层吃不掉点击
    private final Node overlayRoot = new Node(); // 过渡层: 只画不参与命中, 坐标即屏幕坐标
    private final Map<String, Scene> scenes = new HashMap<>();
    private Scene currentScene = null;
    private boolean switching = false; // 防重入: 过渡没完不接第二次切换
    private Focusable presentFocused = null; // 回调侧记录的当前焦点: Router 字段的影子
        public Node getRoot() // Router 的输入根: 名字不变, Router 一行都不用改
        {
            return sceneRoot;
        }
        public Node getOverlayRoot()
        {
            return overlayRoot;
        }
        /** Function: 切场景: 先摘焦点/复位路由, 淡到黑场中点再真正换树
         *  <p>Caller: 菜单/对局按钮回调 */
        public void switchScene(String name, FadeTransition transition)
        {
            Scene next = scenes.get(name);
            if (next == null || switching || (currentScene != null && currentScene.getName().equals(name)))
            {
                return; // 无此场景 / 正在切 / 已在该场景
            }
            switching = true;
            Router.getInstance().setFocused(null); // 走焦点回调: 摘旧焦点 + 清提示点
            Router.getInstance().reset(); // 旧 hover/pressed 缓存指着即将销毁的树
            if (transition == null) // 瞬切: 调试用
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
        
    //-----------------------------------场景装配--------------------------------------- 
    private Node root;
    private Node branch;
    private Node leaf;
    private Button button;
    private TextBoxNode textBox;
    private BoardNode boardNode;
    private int[][] boardData = new int[10][9]; // 占位表: 摆子时记, canReach 要用
    private List<HintNode> hintNodes = new ArrayList<>();
    private BoardState boardState = new BoardState(); // 选中/轮次/走法的唯一真值, 焦点只是它的视觉投影
    private Map<Integer, PieceNode> pieceMap = new HashMap<>(); // id → 棋子: 裁决出 id 后找节点用
    private void buildScenes()
    {
        buildGameScene();
        buildMenuScene();
        buildLoginScene();
        buildSaveScene();
        currentScene = scenes.get(SCENE_GAME); // 默认进棋盘, 保持现有启动观感
        sceneRoot = currentScene.getRoot();
    }
    private void buildGameScene()
    {
        Scene game = new Scene(SCENE_GAME);
        scenes.put(SCENE_GAME, game);
        root = game.getRoot(); // 以下装配代码原样, 全部 addChildren 到 root
        DeskNode desk = new DeskNode(830, 700); // 铺满窗口: 尺寸与 main.java 的 frame 一致
        root.addChildren(desk); // 第一个 child: 画在最底, 棋盘挂在它下面
        desk.addReacton(action ->
        {
            if (action.action() == MouseActionType.LRELEASE) // 抬手取消: 与返回菜单同一套手感
            {
                Router.getInstance().setFocused(null); // 点空白: 文本框失焦走回调摘旧
            }
        });
        branch = new Node();
        leaf = new Node();
        boardNode = new BoardNode();
        desk.addChildren(boardNode); // 棋盘改用 desk 做父: desk 是单位变换, 坐标仍是屏幕空间
        root.addChildren(branch);
        branch.addChildren(leaf);
        branch.setPosition(new Pair(620, 200)); // 右侧栏: 棋盘(26..594)之外
        branch.setSize(new Pair(100, 100));
        GlowShapeElement branchGlow = new GlowShapeElement(new Rectangle(0, 0, 100, 100), new Color(212, 160, 160)); // 柔粉: CSS rgba(212,160,160) 同款
        branch.addElement(branchGlow); // 垫底: 光晕画在红卡下面, 溢出卡片外成柔光
        branch.addAnimation(new BreathAnimation(branchGlow::setGlowAlpha, 0.45, 1.0, 90)); // 90 帧≈2.7s 呼吸
        branch.addElement(new ShapeElement(new Rectangle(0, 0, 100, 100), 1));
        leaf.setSize(new Pair(50, 50)).setPosition(new Pair(10, 10)).setScale(new Pair(2, 2));
        leaf.addElement(new ShapeElement(new Ellipse2D.Double(0, 0, 40, 40), 2));
        leaf.addElement(new ShapeElement(new Rectangle(0, 0, 15, 15), 3));
        GlowTextElement glowText = new GlowTextElement("泛光", new Font("楷体", Font.BOLD, 34), new Color(255, 245, 230), new Color(120, 200, 255));
        Node glowNode = new Node(); // 泛光文字 demo: 光晕贴图只糊一次, 每帧 drawImage+alpha 呼吸
        glowNode.addElement(glowText);
        glowNode.setSize(new Pair(0, 0)); // 纯显示: 命中框收成一点, 不挡点击
        glowNode.setPosition(new Pair(670, 250)); // branch 中心(620+50, 200+50), 叠在 branch 上
        glowNode.addAnimation(new BreathAnimation(glowText::setGlowAlpha, 0.15, 1.0, 60)); // 60 帧≈1.8s 一个呼吸周期
        root.addChildren(glowNode); // branch 之后 add → 画在 branch 上层
        button = new Button();
        root.addChildren(button);
        button.setSize(new Pair(60, 30));
        button.setPosition(new Pair(620, 60)); // 右侧栏
        button.setNeedPaintWithClip(true); // 涟漪裁剪: overlay 画在其后被自动裁进按钮矩形
        button.setClip();                  // clip 为 null 时 g2.clip(null) 是 NPE; button 自身无元素 → 走 0..size 矩形兜底
        button.setSubElement
        (
            new ShapeElement(new Rectangle(0, 0, 60, 30), 1), // NORMAL 红
            new ShapeElement(new Rectangle(0, 0, 60, 30), 3), // PRESSED 绿
            new ShapeElement(new Rectangle(0, 0, 60, 30), 2)  // HOVERED 蓝
        );
        button.addReacton(action ->
        {
            if (action.action() == MouseActionType.LPRESS)
            {
                leaf.removeAnimation(PairTween.class); // 类型化清理: 只清移动, 不殃及涟漪
                leaf.addAnimation(new PairTween(leaf::getVisualOffset, leaf::setVisualOffset, new Pair(30, 0), 40)); // 视觉位移: 真值 (10,10) 不动, 命中框不跟着跑
                button.removeAnimation(RippleOverlay.class); // 先清后加: 连点不叠涟漪
                Pair center = action.position().sub(button.getPosition()); // 父空间点 → 按钮局部空间
                double w = button.getSize().x(), h = button.getSize().y();
                double radius = Math.max(
                        Math.max(Math.hypot(center.x(), center.y()), Math.hypot(w - center.x(), center.y())),
                        Math.max(Math.hypot(center.x(), h - center.y()), Math.hypot(w - center.x(), h - center.y())));
                button.addAnimation(new RippleOverlay(() -> 0, center, radius, 30, 5)); // from=0
                button.removeAnimation(PairTween.class); // 先清后加: 连点不叠位移
                button.addAnimation(new PairTween(button::getVisualOffset, button::setVisualOffset, new Pair(-10, 10), 8)); // 按压: 视觉左下挪, 真值 (620,60) 不动, 8 帧≈240ms
            }
            else if (action.action() == MouseActionType.LRELEASE)
            {
                leaf.removeAnimation(PairTween.class);
                leaf.addAnimation(new PairTween(leaf::getVisualOffset, leaf::setVisualOffset, new Pair(0, 0), 40)); // 松手恒回中性
                button.removeAnimation(PairTween.class);
                button.addAnimation(new PairTween(button::getVisualOffset, button::setVisualOffset, new Pair(0, 0), 8)); // 回中性值, 不写真值
            }
        });
        textBox = new TextBoxNode();
        root.addChildren(textBox);
        textBox.setSize(new Pair(200, 20));
        textBox.setPosition(new Pair(620, 110)); // 右侧栏
        textBox.setSubElement
        (
            new ShapeElement(new Rectangle(0, 0, 200, 20), 1), // NORMAL 蓝
            new ShapeElement(new Rectangle(0, 0, 200, 20), 3), // PRESSED 绿
            new ShapeElement(new Rectangle(0, 0, 200, 20), 3), // HOVERED 绿
            new ShapeElement(new Rectangle(0, 0, 200, 20), 0),  // DISABLED 红
            new ShapeElement(new Rectangle(0, 0, 200, 20), 0)  // FOCUSED 红
        ).addReacton(action ->
        {
            if (action.action() == MouseActionType.LPRESS)
            {
                Router.getInstance().setFocused(textBox);
            }
        });
        setupPieces(); // 全量摆 32 子
        boardState.setup(boardData, true); // 红先: 与占位表共享同一数组, 走子即改 boardData
        boardNode.addReacton(action ->
        {
            if (action.action() == MouseActionType.LPRESS)
            {
                Pair p = action.position().sub(new Pair(BoardNode.PAD, BoardNode.PAD)); // root 空间 → 棋盘局部空间
                Pair cell = boardNode.pointToCell(p);
                if (cell == null) // 格外空白: 只清焦点
                {
                    Router.getInstance().setFocused(null);
                    return;
                }
                moveJudge((int) cell.y(), (int) cell.x()); // pointToCell 装 (c, r): 转格子进判断
            }
        });
        Router.getInstance().addFocusReaction(focus ->
        {
            if (presentFocused != null) // setFocused 逻辑搬进回调: 先摘旧
            {
                presentFocused.setUnfocused();
            }
            presentFocused = focus;
            if (focus != null) // 再挂新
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
                            continue; // 己方占位: 不可达
                        }
                        if (!Rules.canReach(boardData, fr, fc, tr, tc))
                        {
                            continue;
                        }
                        boolean capture = boardData[tr][tc] != 0;
                        int d = capture ? 30 : 18;
                        HintNode hint = new HintNode();
                        hint.setPosition(new Pair(BoardNode.PAD + (int) BoardNode.gridX(tc) - d / 2, BoardNode.PAD + (int) BoardNode.gridY(tr) - d / 2));
                        if (capture) // 红色空心环: 外圆减内圆, 圈住目标棋子
                        {
                            Area ring = new Area(new Ellipse2D.Double(0, 0, d, d));
                            ring.subtract(new Area(new Ellipse2D.Double(6, 6, d - 12, d - 12)));
                            hint.addElement(new ShapeElement(ring, 12)); // 朱砂细环: 纯红太刺, 换 Theme 12
                        }
                        else
                        {
                            hint.addElement(new ShapeElement(new Ellipse2D.Double(0, 0, d, d), 11)); // 半透明深点: 不抢戏
                        }
                        root.addChildren(hint); // 挂根: 画在棋子上层, 吃子点不被盖住
                        hintNodes.add(hint);
                        double dist = Math.hypot(tc - fc, tr - fr); // 到选中点的格距
                        long delay = Math.round(dist * 3); // 每格 3 帧≈30ms: 由近及远涟漪式浮现
                        long total = delay + 8; // 8 帧淡入
                        hint.setVisualAlphaMul(0); // 视觉通道从全透明起: 真值 alphaRate 不动
                        hint.addAnimation(new Tween(hint::getVisualAlphaMul, hint::setVisualAlphaMul, 1, total)
                                .by(t ->
                                {
                                    double start = delay / (double) total; // 延迟段保持透明
                                    double x = (t - start) / (1 - start);
                                    return x <= 0 ? 0 : Easing.EASE_OUT_QUAD.apply(x >= 1 ? 1 : x); // 淡入缓出, 末帧夹回 1
                                }));
                    }
                }
            }
        });

        Button menuBtn = new Button(); // 退出对局: 只知道"离开", 不知道下一个场景是谁
        menuBtn.setSize(new Pair(120, 40));
        menuBtn.setPosition(new Pair(620, 600)); // 右下空白: 避开棋盘(26..594)与右侧栏上方
        menuBtn.setNeedPaintWithClip(true);
        menuBtn.setClip();
        menuBtn.setSubElement
        (
            new ShapeElement(rounded(120, 40), 1),
            new ShapeElement(rounded(120, 40), 3),
            new ShapeElement(rounded(120, 40), 2)
        );
        addPressScale(menuBtn, 120, 40); // 与主界面按钮同一套手感
        menuBtn.addReacton(action ->
        {
            if (action.action() == MouseActionType.CLICK) // 抬手确认: 按下-移出-松开不会走到这
            {
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CLICK);
                game.requestExit(); // 松开才走: 形同按钮抬手确认
            }
        });
        root.addChildren(menuBtn);
        addLabel(menuBtn, "返回菜单", 60, 20, 15); // 挂按钮底下: 按压缩放时字跟着缩; 局部系 (120×40) 的几何中心
        game.setExitRequest(() -> switchScene(SCENE_MENU, new FadeTransition(12, 2, 12))); // 去哪只在这里写死一次
        game.setReset(this::resetGame); // 重开一局: 只挂不接, 由调用点显式触发
        game.setOnExit(() ->
        {
            clearHints(); // 离开对局顺手收掉提示点, 切回来不留残影
        });
    }
    //-----------------------------------场景装配: 主界面---------------------------------------
    private static final int BUTTON_RADIUS = 6; // 圆角: 规格写 2px, 48px 高的按钮上肉眼看不见, 取 6
    /** Function: 圆角块: 按钮/输入框统一形状
     *  <p>Caller: addUiButton / addTextBox / 返回菜单按钮 */
    private static RoundRectangle2D rounded(int w, int h)
    {
        return new RoundRectangle2D.Double(0, 0, w, h, BUTTON_RADIUS * 2, BUTTON_RADIUS * 2); // 圆角半径是弧对角距: ×2 才是视觉半径
    }
    /** Function: 按压缩放: 绕中心缩到 0.96, 松开或挪出一帧内弹回 1; 只写视觉缩放通道
     *  <p>Caller: addUiButton / 返回菜单按钮 */
    private void addPressScale(Button b, int w, int h)
    {
        b.setAnchor(new Pair(w / 2.0, h / 2.0)); // 绕中心: 否则缩小会朝左上角跑
        b.addReacton(action ->
        {
            if (action.action() == MouseActionType.LPRESS)
            {
                scaleTo(b, 0.96, 4); // 40ms: 按下要跟手
            }
            else if (action.action() == MouseActionType.LRELEASE || action.action() == MouseActionType.EXIT)
            {
                scaleTo(b, 1, 8); // 80ms: 回弹比按下慢半拍, 手感才不硬
            }
        });
    }
    /** Function: 视觉缩放补间: 用 ScaleTween 独占一个桶
     *  <p>Caller: addPressScale */
    private void scaleTo(Node node, double target, long frames)
    {
        node.removeAnimation(ScaleTween.class); // 只清缩放桶: Tween 桶里躺着进场淡入, 一并清掉会留下半透明的按钮
        node.addAnimation(new ScaleTween(node, target, frames).by(Easing.EASE_OUT_QUAD));
    }
    private static class ScaleTween extends Tween // 子类=独立分桶: Animator 按 getClass 分桶, alpha 补间不受牵连
    {
        ScaleTween(Node node, double to, long frames)
        {
            super(node::getVisualScaleMul, node::setVisualScaleMul, to, frames);
        }
    }
    /** Function: 统一按钮: 三态圆角块 + 叠字标签 + 按下-松开配对 + 按压缩放
     *  <p>Caller: buildMenuScene / buildLoginScene / buildSaveScene */
    private Button addUiButton(Node parent, String label, int x, int y, int w, int h, Runnable onRelease)
    {
        Button b = new Button();
        b.setSize(new Pair(w, h));
        b.setPosition(new Pair(x, y));
        b.setNeedPaintWithClip(true);
        b.setClip();
        b.setSubElement
        (
            new ShapeElement(rounded(w, h), 1), // NORMAL 炭灰
            new ShapeElement(rounded(w, h), 3), // PRESSED 压暗
            new ShapeElement(rounded(w, h), 2)  // HOVERED 苔绿
        );
        addPressScale(b, w, h);
        b.addReacton(action ->
        {
            if (action.action() == MouseActionType.CLICK) // 抬手确认: 按下-移出-松开不会走到这(Router 的捕获已作废)
            {
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CLICK);
                onRelease.run();
            }
        });
        parent.addChildren(b);
        addLabel(b, label, w / 2, h / 2, 15); // 文字锚点就是几何中心: 只给按钮中心, +11 会把字顶到偏下
        return b;
    }
    /** Function: 可输入框: 点击接焦点, 键盘经 Router.routeKeyAction 窄化到 Inputable 送进来
     *  <p>Caller: buildLoginScene */
    private TextBoxNode addTextBox(Node parent, int x, int y, int w, int h)
    {
        TextBoxNode box = new TextBoxNode();
        box.setSize(new Pair(w, h));
        box.setPosition(new Pair(x, y));
        box.setNeedPaintWithClip(true);
        box.setClip();
        box.setSubElement
        (
            new ShapeElement(rounded(w, h), 22), // NORMAL: 白 92% 面, 读得出是"可填"
            new ShapeElement(rounded(w, h), 22), // PRESSED: 不位移, 只维持面
            new ShapeElement(rounded(w, h), 23), // HOVERED: 苔绿薄雾
            new ShapeElement(rounded(w, h), 22), // DISABLED
            new ShapeElement(rounded(w, h), 23)  // FOCUSED: 苔绿薄雾, 代替外环
        );
        box.addReacton(action ->
        {
            if (action.action() == MouseActionType.LPRESS)
            {
                Router.getInstance().setFocused(box); // 焦点进输入框: Router 才会把按键转给它
            }
        });
        parent.addChildren(box);
        return box;
    }
    /** Function: 纯显示文字: size 收成一点, 不挡点击
     *  <p>Caller: 所有场景装配 */
    private Node addLabel(Node parent, String text, int x, int y, int paintKey)
    {
        Node label = new Node();
        label.setSize(new Pair(0, 0));
        label.setPosition(new Pair(x, y));
        label.addElement(new TextElement(new TextShape(text, new Pair(0, 0)), paintKey));
        parent.addChildren(label);
        return label;
    }
    private static final long UI_FADE = 70; // ≈700ms: 10ms 帧驱动下的动画, 这套风格的节奏基准
    /** Function: 铺满画面的暖白底: 场景根的第一个孩子, 后画的卡才有东西可浮起来;
     *  同时兼任"点空白取消焦点": 卡片/标题都不是 Clickable, 点击会穿过它们落到这一层
     *  <p>Caller: buildMenuScene / buildLoginScene / buildSaveScene */
    private Node addBackdrop(Node root)
    {
        DeskNode backdrop = new DeskNode(830, 700); // 复用底衬: 尺寸/单位变换/key 13 都在里面
        backdrop.addReacton(action ->
        {
            if (action.action() == MouseActionType.LRELEASE) // 抬手才算: 与按钮同一套语义, 拖出去再松开不误触
            {
                Router.getInstance().setFocused(null); // 点任何非输入框的地方 = 输入框失焦
            }
        });
        root.addChildren(backdrop);
        return backdrop;
    }
    /** Function: 卡片描边: 4 条 1px 沙色 30% 线, 不用阴影分区
     *  <p>Caller: 各场景装配 */
    private void addCardBorder(Node card, int w, int h)
    {
        card.addElement(new LineElement(0.5, 0.5, w - 0.5, 0.5, 19, 1f, 0.30f));
        card.addElement(new LineElement(0.5, 0.5, 0.5, h - 0.5, 19, 1f, 0.30f));
        card.addElement(new LineElement(w - 0.5, 0.5, w - 0.5, h - 0.5, 19, 1f, 0.30f));
        card.addElement(new LineElement(0.5, h - 0.5, w - 0.5, h - 0.5, 19, 1f, 0.30f));
    }
    /** Function: 进场淡入: 每个子节点从视觉 alpha 0 升到 1, 按绘制序错峰; 只写视觉通道, 真值不动
     *  <p>Caller: buildXxxScene 的 setOnEnter */
    private void fadeIn(Node parent, double staggerRatio)
    {
        List<Node> children = parent.getChildren();
        int count = children.size();
        for (int i = 0; i < count; i++)
        {
            Node child = children.get(i);
            child.removeAnimation(Tween.class); // 反复进出不叠补间
            child.setVisualAlphaMul(0);
            final double delay = count <= 1 ? 0 : staggerRatio * i / (count - 1); // 归一化延迟: 最后一个正好在窗口末尾收
            Tween tween = new Tween(child::getVisualAlphaMul, child::setVisualAlphaMul, 1, UI_FADE);
            child.addAnimation(tween.by(t -> t <= delay ? 0 : Easing.EASE_IN_OUT_CUBIC.apply((t - delay) / (1 - delay)))); // 延迟段压平在 0, 不另开 Countdown
        }
    }
    /** Function: 场景进场: 卡整体先淡入, 卡内元素错峰跟上
     *  <p>Caller: 三个界面的 setOnEnter */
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
        addBackdrop(menuRoot); // 先铺底: 后画的卡才浮得起来

        Node card = new Node();
        card.setSize(new Pair(420, 400));
        card.setPosition(new Pair(205, 140));
        card.addElement(new ShapeElement(new Rectangle(0, 0, 420, 400), 21)); // key 21: 软白卡面(白 60%)
        addCardBorder(card, 420, 400);
        menuRoot.addChildren(card);

        addLabel(card, "中 国 象 棋", 210, 66, 16); // 标题: 木色, x=卡中线 210
        addUiButton(card, "开始对局", 60, 110, 300, 48, () -> switchScene(SCENE_GAME, new FadeTransition(12, 2, 12)));
        addUiButton(card, "登 录", 60, 172, 300, 48, () -> switchScene(SCENE_LOGIN, new FadeTransition(12, 2, 12)));
        addUiButton(card, "存 档", 60, 234, 300, 48, () -> switchScene(SCENE_SAVE, new FadeTransition(12, 2, 12)));
        addUiButton(card, "退出游戏", 60, 296, 300, 48, () -> System.exit(0));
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

        addLabel(card, "登 录", 200, 60, 16);
        addLabel(card, "账号", 72, 110, 10); // 文字锚点=中心: 40 + 两字宽的一半(32) = 左对齐效果
        TextBoxNode accountBox = addTextBox(card, 40, 124, 320, 40);
        addLabel(card, "密码", 72, 204, 10); // TODO 密码目前明文显示: 掩码要改 TextBoxNode 的 updateSubNode
        TextBoxNode passwordBox = addTextBox(card, 40, 218, 320, 40);
        addUiButton(card, "确 认", 40, 286, 140, 44, () ->
        {
            String account = accountBox.getInputText().trim();
            if (account.isEmpty() || passwordBox.getInputText().isEmpty()) // 空账号/空密码: 不通过, 焦点回到账号框
            {
                Router.getInstance().setFocused(accountBox);
                return;
            }
            currentUser = account; // 这轮只记内存, 不落盘也不校验
            switchScene(SCENE_MENU, new FadeTransition(12, 2, 12));
        });
        addUiButton(card, "返 回", 220, 286, 140, 44, () -> switchScene(SCENE_MENU, new FadeTransition(12, 2, 12)));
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

        addLabel(card, "存 档", 200, 56, 16);
        for (int i = 0; i < 3; i++)
        {
            int y = 96 + i * 90;
            addLabel(card, "槽位 " + (i + 1), 100, y + 26, 10); // 40 + 三字宽的一半(48) + 数字偏移
            final int slot = i + 1;
            addUiButton(card, "存 档", 165, y, 105, 40, () ->
            {
                // TODO 存档落盘: SaveManager 序列化 boardData + 轮次, 写 saves/slot{slot}.txt
            });
            addUiButton(card, "读 档", 285, y, 105, 40, () ->
            {
                // TODO 读档: 反序列化后回写 boardData/boardState, 重摆棋子并切到对局
            });
            if (i > 0) // 槽位之间一条 1px 沙色分隔线: 轻到只起分区作用
            {
                card.addElement(new LineElement(40, y - 14, 360, y - 14, 19, 1f, 0.22f));
            }        }
        addUiButton(card, "返 回", 40, 370, 140, 44, () -> switchScene(SCENE_MENU, new FadeTransition(12, 2, 12)));
        save.setOnEnter(() -> fadeInScene(saveRoot, card));
    }
    public void update()
    {
        if (currentScene != null)
        {
            currentScene.getRoot().update();
        }
        overlayRoot.update(); // 过渡层自己也要 tick, 否则淡入淡出不推进
    }
    public void paint(Graphics2D g)
    {
        if (currentScene != null)
        {
            currentScene.getRoot().paint(g);
        }
        overlayRoot.paint(g); // 最后画: 黑场盖住整个场景
    }
    //-----------------------------------辅助函数---------------------------------------
    /** Function: 根空间坐标 → 格坐标 {row, col} (棋子位置/分发点都在 root 空间)
     *  <p>Caller: 棋子反应/焦点钩子 */
    private int[] cellOf(Pair p)
    {
        int r = (int) Math.round((p.y() - BoardNode.PAD - BoardNode.MARGIN + 26) / (double) BoardNode.CELL);
        int c = (int) Math.round((p.x() - BoardNode.PAD - BoardNode.MARGIN + 26) / (double) BoardNode.CELL);
        return new int[]{r, c};
    }
    //-----------------------------------移子判断---------------------------------------
    private void moveJudge(int tr, int tc)
    {
        if (tr < 0 || tr > 9 || tc < 0 || tc > 8) // 反解越界防手滑
        {
            return;
        }
        switch (boardState.click(tr, tc))
        {
            case SELECTED: // 己方子: 选中 = 聚焦它(变色+撒提示点), 焦点跟着 BoardState 走
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_SELECT);
                Router.getInstance().setFocused(pieceMap.get(boardState.getBoard()[tr][tc]));
                break;
            case MOVED:
            case CAPTURED:
                if (boardState.getCapturedId() != 0) // 淡出+熄灯代替摘树: 动画回调里摘 children 会 CME, setExist(false) 效果等同摘除
                {
                    SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CAPTURE);
                    PieceNode victim = pieceMap.remove(boardState.getCapturedId());
                    victim.addAnimation(new Tween(victim::getVisualAlphaMul, victim::setVisualAlphaMul, 0, 5).by(Easing.EASE_OUT_QUAD)); // 淡出: 视觉通道, 真值 alphaRate 没人碰
                    victim.addAnimation(new Countdown(5, () -> victim.setExist(false))); // 同帧数后熄灯: 隐形+休眠+点不到, 残骸等换场景回收
                }
                else
                {
                    SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_MOVE);
                }
                pieceMap.get(boardState.getBoard()[boardState.getToRow()][boardState.getToCol()]).moveTo(boardState.getToRow(), boardState.getToCol());
                Router.getInstance().setFocused(null); // 走完清焦: 撤提示点, 轮到对方
                break;
            case DESELECTED: 
                Router.getInstance().setFocused(null);
                break;
            case IGNORED: 
                break;
        }
    }
    /** Function: 标准开局全量摆 32 子并记录 boardData 占位; canReach 撒提示点依赖占位表
     *  <p>Caller: buildScene */
    private void setupPieces()
        {
            String[][] board =
        {
            {"車", "馬", "象", "士", "將", "士", "象", "馬", "車"}, // 黑底线 row0
            {"", "", "", "", "", "", "", "", ""},
            {"", "炮", "", "", "", "", "", "炮", ""},               // 黑炮 (2,1)/(2,7)
            {"卒", "", "卒", "", "卒", "", "卒", "", "卒"},          // 黑卒 row3 偶列
            {"", "", "", "", "", "", "", "", ""},
            {"", "", "", "", "", "", "", "", ""},
            {"兵", "", "兵", "", "兵", "", "兵", "", "兵"},          // 红兵 row6 偶列
            {"", "炮", "", "", "", "", "", "炮", ""},               // 红炮 (7,1)/(7,7)
            {"", "", "", "", "", "", "", "", ""},
            {"車", "馬", "相", "仕", "帥", "仕", "相", "馬", "車"}  // 红底线 row9
        };
        for (int r = 0; r < 10; r++)
        {
            for (int c = 0; c < 9; c++)
            {
                if (board[r][c].isEmpty())
                {
                    continue;
                }
                PieceNode piece = new PieceNode(board[r][c], r >= 5); // 红在下(row5-9), 黑在上
                piece.setPosition(new Pair(BoardNode.PAD + (int) BoardNode.gridX(c) - 26, BoardNode.PAD + (int) BoardNode.gridY(r) - 26)); // 格心 −26 = 元素框左上角
                boardData[r][c] = pieceId(r, c);
                pieceMap.put(boardData[r][c], piece);
                root.addChildren(piece);
                piece.addReacton(action ->
                {
                    if (action.action() == MouseActionType.LPRESS)
                    {
                        int[] cell = cellOf(piece.getPosition());
                        moveJudge(cell[0], cell[1]); // 点己子=选/换选, 点敌子=吃子裁决: 统一入口
                        piece.removeAnimation(Tween.class); // 视觉通道清场: 连点不叠(只清特效, 真值位移不受影响)
                        piece.addAnimation(new Tween(piece::getVisualScaleMul, piece::setVisualScaleMul, 0.85, 20).by(Easing.EASE_OUT_ELASTIC)); // 按压缩小: 绕棋子中心, 无需位置补偿
                    }
                    else if (action.action() == MouseActionType.ENTER)
                    {
                        piece.removeAnimation(Tween.class); // 悬停与按压共用视觉通道, 先清后加防叠
                        piece.addAnimation(new Tween(piece::getVisualScaleMul, piece::setVisualScaleMul, 1.08, 10).by(Easing.EASE_OUT_QUAD)); // 悬停: 放大到 108%
                    }
                    else if (action.action() == MouseActionType.LRELEASE)
                    {
                        piece.removeAnimation(Tween.class); // 恢复到中性值 1: 真值全程没人碰, 无需记账
                        piece.addAnimation(new Tween(piece::getVisualScaleMul, piece::setVisualScaleMul, 1, 20).by(Easing.EASE_OUT_ELASTIC));
                    }
                    else if (action.action() == MouseActionType.EXIT)
                    {
                        piece.removeAnimation(Tween.class); // 按住移出当松开
                        piece.addAnimation(new Tween(piece::getVisualScaleMul, piece::setVisualScaleMul, 1, 20).by(Easing.EASE_OUT_ELASTIC));
                    }
                });
            }
        }
    }
    //-----------------------------------提示点---------------------------------------
    /** Function: 摘掉当前全部提示点
     *  <p>Caller: 焦点钩子 */
    private void clearHints()
    {
        for (HintNode hint : hintNodes)
        {
            root.removeChildren(hint);
        }
        hintNodes.clear();
    }
    /** Function: 重开一局: 旧棋子清动画+视觉归真+隐藏摘树, 再按初始阵全量重摆
     *  <p>Caller: Scene.reset → game.setReset */
    private void resetGame()
    {
        Router.getInstance().setFocused(null); // 走焦点回调: 摘旧焦点 + 撤提示点(回调被换掉时下面的 clearHints 兜底)
        presentFocused = null; // 镜像字段跟着清: setFocused(null) 在已无焦点时会早退, 不清就留死引用
        clearHints();
        for (Node child : new ArrayList<>(root.getChildren())) // 快照: 下面要摘节点, 不能直接遍历活动表
        {
            if (child instanceof PieceNode piece)
            {
                piece.clearAnimations(); // 取消: dispose 是空实现, 收尾不跑(吃子 Countdown 的 setExist 可能还没执行)
                piece.alignVisualTree(); // 归真: 半路的偏移/缩放/透明度全部作废, 屏幕回到真值
                piece.setExist(false); // 隐藏: 兜住 Countdown 被掐掉的残骸
                root.removeChildren(piece); // 摘树回收: 隐形节点不再参与 children 遍历
            }
        }
        pieceMap.clear();
        for (int r = 0; r < 10; r++)
        {
            for (int c = 0; c < 9; c++)
            {
                boardData[r][c] = 0; // 清占位: 走子改过的格子要归零, 否则 setupPieces 只覆盖有子的格
            }
        }
        setupPieces(); // 新建 32 子并重填 boardData/pieceMap
        boardState.setup(boardData, true); // 红先: 与占位表共享同一数组
        Router.getInstance().reset(); // 清 pressedNode/lastHitInfo/hoveredTargets(可能指着已摘的棋子)
    }
    /** Function: (row,col)→标准开局 id 编码(红1-16/黑17-32), Rules 靠 (id−1)%16 认兵种
     *  <p>Caller: setupPieces */
    private int pieceId(int r, int c)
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