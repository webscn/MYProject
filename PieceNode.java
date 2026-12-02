import java.awt.geom.Ellipse2D;
import java.util.List;
import java.util.function.Consumer;
import java.util.ArrayList;
public class PieceNode extends Node implements Clickable, Focusable
{
        public PieceNode(String glyph, boolean red)
        {
            super();
            redSide = red;
            double d = 52;
            setSize(new Pair(d, d));
            setNeedCheckWithShape(true);
            setAnchor(new Pair(d / 2, d / 2));
            initSubElements(d);
            Node textNode = new Node();
            textNode.setSize(new Pair(0, 0));
            textNode.setPosition(new Pair(d / 2, d / 2));
            textNode.addElement(new TextElement(new TextShape(glyph, new Pair(0, 0)), 4));
            addChildren(textNode);
        }
    private boolean redSide; public boolean isRedSide() { return redSide; }

    private List<Consumer<MouseAction>> reactions = new ArrayList<>();
    public List<Consumer<MouseAction>> getReactions()
    {
        return reactions;
    }

    @Override public void update()
    {
        updateShownElements();
        super.update();
    }

    protected ButtonState state = ButtonState.NORMAL; public ButtonState getState() { return state; }
        public void setState(ButtonState newState)
        {
            if (state == newState)
            {
                return;
            }
            state = newState;
            subDirty = true;
        }
    protected ShapeElement[][] subElements = new ShapeElement[10][];
        protected void initSubElements(double d)
        {
            ShapeElement[] normal = new ShapeElement[]
            {
                new ShapeElement(new Ellipse2D.Double(2, 4, d, d), 7),
                new ShapeElement(new Ellipse2D.Double(0, 0, d, d), redSide ? 5 : 6)
            };
            ShapeElement[] focused = new ShapeElement[]
            {
                new ShapeElement(new Ellipse2D.Double(2, 4, d, d), 7),
                new ShapeElement(new Ellipse2D.Double(0, 0, d, d), redSide ? 8 : 9)
            };
            subElements[ButtonState.NORMAL.getCode()] = normal;
            subElements[ButtonState.PRESSED.getCode()] = normal;
            subElements[ButtonState.HOVERED.getCode()] = normal;
            subElements[ButtonState.DISABLED.getCode()] = normal;
            subElements[ButtonState.FOCUSED.getCode()] = focused;
        }
    protected void updateShownElements()
    {
        if (subDirty)
        {
            clearElement();
            for (ShapeElement element : subElements[state.getCode()])
            {
                addElement(element);
            }
            subDirty = false;
        }
    }
    protected boolean subDirty = true;

    public void moveTo(int tr, int tc)
    {
        Pair target = new Pair(BoardNode.PAD + (int) BoardNode.gridX(tc) - 26, BoardNode.PAD + (int) BoardNode.gridY(tr) - 26);
        Pair screen = getPosition().add(getVisualOffset());
        removeAnimation(PairTween.class);
        setPosition(target);
        setVisualOffset(screen.sub(target));
        addAnimation(new PairTween(this::getVisualOffset, this::setVisualOffset, new Pair(0, 0), 20).by(Easing.EASE_OUT_QUAD));
    }
    public void changeState(MouseAction event)
    {
        if (state == ButtonState.FOCUSED)
        {
            return;
        }
        switch (event.action())
        {
            case MouseActionType.ENTER:
                setState(ButtonState.HOVERED);
                break;
            case MouseActionType.LRELEASE:
                setState(ButtonState.HOVERED);
                break;
            case MouseActionType.EXIT:
                setState(ButtonState.NORMAL);
                break;
            case MouseActionType.LPRESS:
                setState(ButtonState.PRESSED);
                break;
            default:
                break;
        }
        return;
    }

}
