package chess;

import framework.Clickable;
import framework.EasingCurve;
import framework.Focusable;
import framework.MouseAction;
import framework.MouseActionType;
import framework.Node;
import framework.Vec2;
import framework.VecTween;
import framework.widget.ButtonState;
import framework.widget.ShapeElement;
import framework.widget.TextElement;
import framework.widget.TextLayout;

import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
public class ChessPieceNode extends Node implements Clickable, Focusable
{
        public ChessPieceNode(String glyph, boolean red)
        {
            super();
            redSide = red;
            double d = 52;
            setSize(new Vec2(d, d));
            setHitTestUsingElementShape(true);
            setAnchor(new Vec2(d / 2, d / 2));
            initSubElements(d);
            Node textNode = new Node();
            textNode.setSize(new Vec2(0, 0));
            textNode.setPosition(new Vec2(d / 2, d / 2));
            textNode.addElement(new TextElement(new TextLayout(glyph, new Vec2(0, 0)), 4));
            addChild(textNode);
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
        public void applyState(ButtonState newState)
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
            clearElements();
            for (ShapeElement element : subElements[state.getCode()])
            {
                addElement(element);
            }
            subDirty = false;
        }
    }
    protected boolean subDirty = true;

    public void animateMoveTo(int tr, int tc)
    {
        Vec2 target = new Vec2(ChessBoardNode.PAD + (int) ChessBoardNode.cellCenterX(tc) - 26, ChessBoardNode.PAD + (int) ChessBoardNode.cellCenterY(tr) - 26);
        Vec2 screen = getPosition().add(getVisualOffset());
        removeAnimationsOfType(VecTween.class);
        setPosition(target);
        setVisualOffset(screen.sub(target));
        addAnimation(new VecTween(this::getVisualOffset, this::setVisualOffset, new Vec2(0, 0), 20).by(EasingCurve.EASE_OUT_QUAD));
    }
    public void updateStateFor(MouseAction event)
    {
        if (state == ButtonState.FOCUSED)
        {
            return;
        }
        switch (event.action())
        {
            case MouseActionType.ENTER:
                applyState(ButtonState.HOVERED);
                break;
            case MouseActionType.LEFT_RELEASE:
                applyState(ButtonState.HOVERED);
                break;
            case MouseActionType.EXIT:
                applyState(ButtonState.NORMAL);
                break;
            case MouseActionType.LEFT_PRESS:
                applyState(ButtonState.PRESSED);
                break;
            default:
                break;
        }
        return;
    }

}
