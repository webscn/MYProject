import java.awt.geom.Line2D;
import java.util.List;
import java.util.function.Consumer;
import java.util.ArrayList;
public class BoardNode extends Node implements Clickable
{
    public static final int CELL = 62;
    public static final int PAD = 26;
    public static final int MARGIN = 36;
    private final List<Line2D> gridLines = new ArrayList<>();
    private Pair mouseWorld = null;
    public BoardNode()
    {
        super();
        int w = MARGIN * 2 + CELL * 8;
        int h = MARGIN * 2 + CELL * 9;
        setSize(new Pair(w, h));
        setPosition(new Pair(PAD, PAD));
        buildElements(w, h);
        addReacton(this::onMouse);
        addAnimation(new GridRevealOverlay(this::getMouseWorld, gridLines, 20).by(Easing.EASE_OUT_QUAD));
    }
    public Pair getMouseWorld()
    {
        return mouseWorld;
    }

    private void onMouse(MouseAction action)
    {
        if (action.action() == MouseActionType.EXIT)
        {
            mouseWorld = null;
            return;
        }
        mouseWorld = new Pair((action.x() - getPosition().x()) / getScale().x(),
                              (action.y() - getPosition().y()) / getScale().y());
    }
    public static double gridX(int col){return MARGIN + col * CELL;}
    public static double gridY(int row){return MARGIN + row * CELL;}

    private void buildElements(int w, int h)
    {
        addElement(new ShapeElement(new java.awt.Rectangle.Double(0, 0, w, h), 4));
        for (int r = 0; r < 10; r++)
        {
            gridLine(gridX(0), gridY(r) + 0.5, gridX(8), gridY(r) + 0.5);
        }
        for (int c = 0; c < 9; c++)
        {
            double x = gridX(c) + 0.5;
            if (c == 0 || c == 8)
            {
                gridLine(x, gridY(0), x, gridY(9));
            }
            else
            {
                gridLine(x, gridY(0), x, gridY(4));
                gridLine(x, gridY(5), x, gridY(9));
            }
        }
        gridLine(gridX(3), gridY(0), gridX(5), gridY(2));
        gridLine(gridX(5), gridY(0), gridX(3), gridY(2));
        gridLine(gridX(3), gridY(7), gridX(5), gridY(9));
        gridLine(gridX(5), gridY(7), gridX(3), gridY(9));
        double riverY = (gridY(4) + gridY(5)) / 2.0;
        addElement(new TextElement(new TextShape("楚 河", new Pair(gridX(2), riverY)), 10));
        addElement(new TextElement(new TextShape("漢 界", new Pair(gridX(6), riverY)), 10));
    }

    private void gridLine(double x1, double y1, double x2, double y2)
    {
        gridLines.add(new Line2D.Double(x1, y1, x2, y2));
        addElement(new LineElement(x1, y1, x2, y2, 20, 1f));
    }

    private List<Consumer<MouseAction>> reactions = new ArrayList<>();
    public List<Consumer<MouseAction>> getReactions()
    {
        return reactions;
    }
    public Pair pointToCell(Pair point)
    {
        int c = (int) Math.round((point.x() - MARGIN) / (double) CELL);
        int r = (int) Math.round((point.y() - MARGIN) / (double) CELL);
        if (c < 0 || c > 8 || r < 0 || r > 9)
        {
            return null;
        }
        double dx = point.x() - gridX(c);
        double dy = point.y() - gridY(r);
        if (Math.sqrt(dx * dx + dy * dy) > 31)
        {
            return null;
        }
        return new Pair(c, r);
    }
}
