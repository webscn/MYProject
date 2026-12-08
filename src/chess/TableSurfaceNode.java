package chess;

import framework.Clickable;
import framework.GlassTheme;
import framework.MouseAction;
import framework.Node;
import framework.Vec2;
import framework.widget.ShapeElement;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
public class TableSurfaceNode extends Node implements Clickable
{
    private final List<Consumer<MouseAction>> reactions = new ArrayList<>();
    public TableSurfaceNode(int width, int height)
    {
        super();
        setSize(new Vec2(width, height));
        setPosition(new Vec2(0, 0));
        addElement(new ShapeElement(new Rectangle(0, 0, width, height), GlassTheme.KEY_BLACK));
    }
    public List<Consumer<MouseAction>> getReactions()
    {
        return reactions;
    }
}
