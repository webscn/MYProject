package framework;

import framework.widget.LineElement;
import framework.widget.ShapeElement;
import framework.widget.TextBoxNode;

import java.awt.geom.Area;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/** Function: 场景装配常用件(圆角卡片描边/输入框/交错淡入/背景挂载), 与具体业务无关。
 *  <p>Caller: 各场景装配时调用 */
public final class UiAssembly
{
    private static final long UI_FADE = 70;

    private UiAssembly()
    {
    }
    /** 带聚焦反应的圆角输入框 */
    public static TextBoxNode createTextBox(Node parent, int x, int y, int w, int h)
    {
        TextBoxNode box = new TextBoxNode();
        box.setSize(new Vec2(w, h));
        box.setPosition(new Vec2(x, y));
        box.setClipFromElementShapes();
        box.setStateElements
        (
            new ShapeElement(UiFactory.createRoundedRect(w, h, 12), GlassTheme.KEY_FILL),
            new ShapeElement(UiFactory.createRoundedRect(w, h, 12), GlassTheme.KEY_FILL_PRESSED),
            new ShapeElement(UiFactory.createRoundedRect(w, h, 12), GlassTheme.KEY_FILL_HOVER),
            new ShapeElement(UiFactory.createRoundedRect(w, h, 12), GlassTheme.KEY_FILL_HOVER),
            new ShapeElement(UiFactory.createRoundedRect(w, h, 12), GlassTheme.KEY_BORDER)
        );
        box.addMouseReaction(action ->
        {
            if (action.action() == MouseActionType.LEFT_PRESS)
            {
                InputRouter.getInstance().setFocused(box);
            }
        });
        parent.addChild(box);
        return box;
    }
    /** 圆角卡片描边: 四条半透明边线, 主题色 19 (仅用于直角卡片) */
    public static void addCardBorder(Node card, int w, int h)
    {
        card.addElement(new LineElement(0.5, 0.5, w - 0.5, 0.5, GlassTheme.KEY_BORDER, 1f, 0.30f));
        card.addElement(new LineElement(0.5, 0.5, 0.5, h - 0.5, GlassTheme.KEY_BORDER, 1f, 0.30f));
        card.addElement(new LineElement(w - 0.5, 0.5, w - 0.5, h - 0.5, GlassTheme.KEY_BORDER, 1f, 0.30f));
        card.addElement(new LineElement(0.5, h - 0.5, w - 0.5, h - 0.5, GlassTheme.KEY_BORDER, 1f, 0.30f));
    }

    /** 圆角卡片描边: 与外层卡片的圆角同心, 用环形填充画出 1.5px 边框(玻璃亮边)。
     *  <p>直角卡片请用 {@link #addCardBorder}, 圆角卡片请用本方法, 两者不可混用。 */
    public static void addRoundedCardBorder(Node card, int w, int h)
    {
        Area outer = new Area(UiFactory.createRoundedRect(w, h));
        outer.subtract(new Area(new RoundRectangle2D.Double(1.5, 1.5, w - 3, h - 3, 9, 9)));
        card.addElement(new ShapeElement(outer, GlassTheme.KEY_BORDER));
    }
    /** 子节点按序错峰淡入 */
    public static void addStaggeredFadeIn(Node parent, double staggerRatio)
    {
        List<Node> children = parent.getChildren();
        int count = children.size();
        for (int i = 0; i < count; i++)
        {
            Node child = children.get(i);
            child.removeAnimationsOfType(ValueTween.class);
            child.setOpacity(0);
            final double delay = count <= 1 ? 0 : staggerRatio * i / (count - 1);
            ValueTween tween = new ValueTween(child::getOpacity, child::setOpacity, 1, UI_FADE);
            child.addAnimation(tween.by(t -> t <= delay ? 0 : EasingCurve.EASE_IN_OUT_CUBIC.apply((t - delay) / (1 - delay))));
        }
    }
    /** 场景整体: 背景先淡入, 卡片随后错峰 */
    public static void fadeInScene(Node root, Node card)
    {
        addStaggeredFadeIn(root, 0.0);
        addStaggeredFadeIn(card, 0.55);
    }
    /** 挂背景层并接管"点空白取消聚焦"; 背景节点由调用方提供, 框架不依赖具体背景 */
    public static <T extends Node & Clickable> Node addBackdrop(Node root, T backdrop)
    {
        backdrop.addMouseReaction(action ->
        {
            if (action.action() == MouseActionType.LEFT_RELEASE)
            {
                InputRouter.getInstance().setFocused(null);
            }
        });
        root.addChild(backdrop);
        return backdrop;
    }
}
