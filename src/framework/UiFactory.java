package framework;

import framework.widget.Button;
import framework.widget.GradientElement;
import framework.widget.ShapeElement;
import framework.widget.TextElement;
import framework.widget.TextLayout;

import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
public final class UiFactory
{
    private static final int RADIUS = 6;
    private UiFactory()
    {
    }

    public static RoundRectangle2D createRoundedRect(int w, int h)
    {
        return new RoundRectangle2D.Double(0, 0, w, h, RADIUS * 2, RADIUS * 2);
    }

    /** Function: 指定圆角的圆角矩形 —— 玻璃卡片用 32/20, 胶囊按钮用 999。 */
    public static RoundRectangle2D createRoundedRect(int w, int h, int radius)
    {
        return new RoundRectangle2D.Double(0, 0, w, h, radius * 2.0, radius * 2.0);
    }

    /**
     * Function: 玻璃按钮 —— 半透明白填充 + 亮边, 悬停变亮、按下变暗, 文字用玻璃白。
     * 与 {@link #createButton} 的区别只在配色与圆角, 交互链路(命中/按压缩放/点击音)完全一致。
     */
    public static Button createGlassButton(Node parent, String label, int x, int y, int w, int h, int radius, Runnable onRelease)
    {
        Shape shape = createRoundedRect(w, h, radius);
        Button b = new Button();
        b.setSize(new Vec2(w, h));
        b.setPosition(new Vec2(x, y));
        b.setClipFromElementShapes();
        b.setStateElements
        (
            new ShapeElement(shape, GlassTheme.KEY_FILL),
            new ShapeElement(shape, GlassTheme.KEY_FILL_PRESSED),
            new ShapeElement(shape, GlassTheme.KEY_FILL_HOVER)
        );
        pressScale(b, w, h);
        b.addMouseReaction(action ->
        {
            if (action.action() == MouseActionType.CLICK)
            {
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CLICK);
                onRelease.run();
            }
        });
        parent.addChild(b);
        createLabel(b, label, w / 2, h / 2, GlassTheme.KEY_BUTTON_TEXT);
        return b;
    }

    /** Function: 玻璃主按钮 —— 蓝紫渐变实底 + 白字, 对应网页的 .btn-primary。 */
    public static Button createPrimaryButton(Node parent, String label, int x, int y, int w, int h, int radius, Runnable onRelease)
    {
        Shape shape = createRoundedRect(w, h, radius);
        Button b = new Button();
        b.setSize(new Vec2(w, h));
        b.setPosition(new Vec2(x, y));
        b.setClipFromElementShapes();
        b.setStateElements
        (
            GradientElement.primary(shape, 1.0),
            GradientElement.primary(shape, 0.82),
            GradientElement.primary(shape, 1.16)
        );
        b.addMouseReaction(action ->
        {
            if (action.action() == MouseActionType.CLICK)
            {
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CLICK);
                onRelease.run();
            }
        });
        parent.addChild(b);
        createLabel(b, label, w / 2, h / 2, GlassTheme.KEY_BUTTON_TEXT);
        return b;
    }

    public static Shape roundLeft(int w, int h)
    {
        Area area = new Area(createRoundedRect(w, h));
        area.add(new Area(new Rectangle2D.Double(RADIUS, 0, w - RADIUS, h)));
        return area;
    }

    public static Shape roundRight(int w, int h)
    {
        Area area = new Area(createRoundedRect(w, h));
        area.add(new Area(new Rectangle2D.Double(0, 0, w - RADIUS, h)));
        return area;
    }

    public static Node createLabel(Node parent, String text, int x, int y, int paintKey)
    {
        Node node = new Node();
        node.setSize(new Vec2(0, 0));
        node.setPosition(new Vec2(x, y));
        node.addElement(new TextElement(new TextLayout(text, new Vec2(0, 0)), paintKey));
        parent.addChild(node);
        return node;
    }

    public static Button createButton(Node parent, String label, int x, int y, int w, int h, Runnable onRelease)
    {
        return createButton(parent, label, x, y, w, h, true, true, 1, 3, 2, 15, onRelease);
    }

    public static Button createButton(Node parent, String label, int x, int y, int w, int h,
            boolean roundLeft, boolean roundRight, Runnable onRelease)
    {
        return createButton(parent, label, x, y, w, h, roundLeft, roundRight, 1, 3, 2, 15, onRelease);
    }

    public static Button createButton(Node parent, String label, int x, int y, int w, int h,
            boolean roundLeft, boolean roundRight, int normalKey, int pressedKey, int hoveredKey, int textKey,
            Runnable onRelease)
    {
        Shape shape;
        if (roundLeft && roundRight)
        {
            shape = createRoundedRect(w, h);
        }
        else if (roundLeft)
        {
            shape = roundLeft(w, h);
        }
        else if (roundRight)
        {
            shape = roundRight(w, h);
        }
        else
        {
            shape = new Rectangle2D.Double(0, 0, w, h);
        }
        Button b = new Button();
        b.setSize(new Vec2(w, h));
        b.setPosition(new Vec2(x, y));
        b.setClipFromElementShapes();
        b.setStateElements
        (
            new ShapeElement(shape, normalKey),
            new ShapeElement(shape, pressedKey),
            new ShapeElement(shape, hoveredKey)
        );
        pressScale(b, w, h);
        b.addMouseReaction(action ->
        {
            if (action.action() == MouseActionType.CLICK)
            {
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CLICK);
                onRelease.run();
            }
        });
        parent.addChild(b);
        createLabel(b, label, w / 2, h / 2, textKey);
        return b;
    }

    public static void pressScale(Button b, int w, int h)
    {
        b.setAnchor(new Vec2(w / 2.0, h / 2.0));
        b.addMouseReaction(action ->
        {
            if (action.action() == MouseActionType.LEFT_PRESS)
            {
                scaleTo(b, 0.96, 4);
            }
            else if (action.action() == MouseActionType.LEFT_RELEASE || action.action() == MouseActionType.EXIT)
            {
                scaleTo(b, 1, 8);
            }
        });
    }

    private static void scaleTo(Node node, double target, long frames)
    {
        node.removeAnimationsForKey("scale");
        node.addAnimation("scale", new ValueTween(node::getVisualScaleMultiplier, node::setVisualScaleMultiplier, target, frames)
            .by(EasingCurve.EASE_OUT_QUAD));
    }
}
