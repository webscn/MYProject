import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
public final class Ui
{
    private static final int RADIUS = 6;
    private Ui()
    {
    }

    public static RoundRectangle2D rounded(int w, int h)
    {
        return new RoundRectangle2D.Double(0, 0, w, h, RADIUS * 2, RADIUS * 2);
    }

    public static Shape roundLeft(int w, int h)
    {
        Area area = new Area(rounded(w, h));
        area.add(new Area(new Rectangle2D.Double(RADIUS, 0, w - RADIUS, h)));
        return area;
    }

    public static Shape roundRight(int w, int h)
    {
        Area area = new Area(rounded(w, h));
        area.add(new Area(new Rectangle2D.Double(0, 0, w - RADIUS, h)));
        return area;
    }

    public static Node label(Node parent, String text, int x, int y, int paintKey)
    {
        Node node = new Node();
        node.setSize(new Pair(0, 0));
        node.setPosition(new Pair(x, y));
        node.addElement(new TextElement(new TextShape(text, new Pair(0, 0)), paintKey));
        parent.addChildren(node);
        return node;
    }

    public static Button button(Node parent, String label, int x, int y, int w, int h, Runnable onRelease)
    {
        return button(parent, label, x, y, w, h, true, true, 1, 3, 2, 15, onRelease);
    }

    public static Button button(Node parent, String label, int x, int y, int w, int h,
            boolean roundLeft, boolean roundRight, Runnable onRelease)
    {
        return button(parent, label, x, y, w, h, roundLeft, roundRight, 1, 3, 2, 15, onRelease);
    }

    public static Button button(Node parent, String label, int x, int y, int w, int h,
            boolean roundLeft, boolean roundRight, int normalKey, int pressedKey, int hoveredKey, int textKey,
            Runnable onRelease)
    {
        Shape shape;
        if (roundLeft && roundRight)
        {
            shape = rounded(w, h);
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
        b.setSize(new Pair(w, h));
        b.setPosition(new Pair(x, y));
        b.setNeedPaintWithClip(true);
        b.setClip();
        b.setSubElement
        (
            new ShapeElement(shape, normalKey),
            new ShapeElement(shape, pressedKey),
            new ShapeElement(shape, hoveredKey)
        );
        pressScale(b, w, h);
        b.addReacton(action ->
        {
            if (action.action() == MouseActionType.CLICK)
            {
                SoundPlayer.getInstance().playSlot(SoundPlayer.FILE_CLICK);
                onRelease.run();
            }
        });
        parent.addChildren(b);
        label(b, label, w / 2, h / 2, textKey);
        return b;
    }

    public static void pressScale(Button b, int w, int h)
    {
        b.setAnchor(new Pair(w / 2.0, h / 2.0));
        b.addReacton(action ->
        {
            if (action.action() == MouseActionType.LPRESS)
            {
                scaleTo(b, 0.96, 4);
            }
            else if (action.action() == MouseActionType.LRELEASE || action.action() == MouseActionType.EXIT)
            {
                scaleTo(b, 1, 8);
            }
        });
    }

    private static void scaleTo(Node node, double target, long frames)
    {
        node.removeAnimation("scale");
        node.addAnimation("scale", new Tween(node::getVisualScaleMul, node::setVisualScaleMul, target, frames)
            .by(Easing.EASE_OUT_QUAD));
    }
}
