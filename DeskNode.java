import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
public class DeskNode extends Node implements Clickable
{
    private final List<Consumer<MouseAction>> reactions = new ArrayList<>();
    public DeskNode(int width, int height)
    {
        super();
        setSize(new Pair(width, height));
        setPosition(new Pair(0, 0));
        addElement(new ShapeElement(new Rectangle(0, 0, width, height), 13));
    }
    public List<Consumer<MouseAction>> getReactions()
    {
        return reactions;
    }
}
