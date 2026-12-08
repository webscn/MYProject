package chess;

import framework.Clickable;
import framework.EasingCurve;
import framework.Focusable;
import framework.GameConstants;
import framework.GlassTheme;
import framework.MouseAction;
import framework.Node;
import framework.Vec2;
import framework.ThemePalette;
import framework.VecTween;
import framework.fx.PieceGlow;
// import framework.fx.OrbitRing;
import framework.widget.ButtonState;
import framework.widget.ControlState;
import framework.widget.ShapeElement;
import framework.widget.TextElement;
import framework.widget.TextLayout;

import java.awt.Color;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
public class ChessPieceNode extends Node implements Clickable, Focusable
{
    private final PieceGlow glow;
    // private final OrbitRing orbit;
        public ChessPieceNode(String glyph, boolean red)
        {
            super();
            redSide = red;
            double d = GameConstants.PIECE_DIAMETER;
            setSize(new Vec2(d, d));
            setHitTestUsingElementShape(true);
            setAnchor(new Vec2(GameConstants.PIECE_CELL_HALF_OFFSET, GameConstants.PIECE_CELL_HALF_OFFSET));
            initSubElements(d);
            glow = new PieceGlow(d, red ? GlassTheme.PIECE_RED_EDGE : GlassTheme.PIECE_BLACK_EDGE);
            addAnimation(glow);
            // orbit = new OrbitRing(d, red ? GlassTheme.PIECE_RED_EDGE : GlassTheme.PIECE_BLACK_EDGE);
            // addAnimation(orbit);
            Node textNode = new Node();
            textNode.setSize(new Vec2(0, 0));
            textNode.setPosition(new Vec2(d / 2, d / 2));
            textNode.addElement(new TextElement(new TextLayout(glyph, new Vec2(0, 0)),
                    red ? GlassTheme.KEY_PIECE_RED_TEXT : GlassTheme.KEY_PIECE_BLACK_TEXT));
            addChild(textNode);
        }
    private boolean redSide; public boolean isRedSide() { return redSide; }

    /**
     * Function: 被吃掉时爆散用的三色(棋子底色 / 光晕色 / 高光色)。
     * 每次返回新数组但元素是共享常量与字面色, 调用开销可忽略。
     */
    public Color[] getCapturePalette()
    {
        return redSide
                ? new Color[]{ GlassTheme.PIECE_RED_TEXT, GlassTheme.PIECE_RED_EDGE, ThemePalette.SAND }
                : new Color[]{ GlassTheme.PIECE_BLACK_TEXT, GlassTheme.PIECE_BLACK_EDGE, GlassTheme.BLUE };
    }


    /** Function: 当前光晕强度(0~1), 供探针与调试观察缓动是否到位。 */
    public double getGlowStrength() { return glow.getCurrentStrength(); }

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

    private final ControlState control = new ControlState();

    /** Function: 当前应该显示的视觉状态（由悬停/按压/选中三个状态位推导）。 */
    public ButtonState getState() { return control.derive(); }

    @Override
    public void setFocused(boolean focused)
    {
        if (control.setFocused(focused))
        {
            subDirty = true;
            refreshGlow();
        }
    }
        private void refreshGlow()
        {
            double strength = control.isFocused() ? 1.0
                    : control.isPressed() ? 0.75
                    : control.isHovered() ? 0.50
                    : 0.0;
            glow.setTargetStrength(strength);
        }
    protected ShapeElement[][] subElements = new ShapeElement[10][];
        protected void initSubElements(double d)
        {
            java.awt.geom.Area edge = new java.awt.geom.Area(new Ellipse2D.Double(0.5, 0.5, d - 1, d - 1));
            edge.subtract(new java.awt.geom.Area(new Ellipse2D.Double(2.5, 2.5, d - 5, d - 5)));
            ShapeElement[] normal = new ShapeElement[]
            {
                new ShapeElement(new Ellipse2D.Double(2, 4, d, d), 7),
                new ShapeElement(new Ellipse2D.Double(0, 0, d, d), redSide ? GlassTheme.KEY_PIECE_RED_GLASS : GlassTheme.KEY_PIECE_BLACK_GLASS),
                new ShapeElement(edge, redSide ? GlassTheme.KEY_PIECE_RED_EDGE : GlassTheme.KEY_PIECE_BLACK_EDGE)
            };
            subElements[ButtonState.NORMAL.getCode()] = normal;
            subElements[ButtonState.PRESSED.getCode()] = normal;
            subElements[ButtonState.HOVERED.getCode()] = normal;
            subElements[ButtonState.DISABLED.getCode()] = normal;
            subElements[ButtonState.FOCUSED.getCode()] = normal;
        }
    protected void updateShownElements()
    {
        if (subDirty)
        {
            clearElements();
            for (ShapeElement element : subElements[getState().getCode()])
            {
                addElement(element);
            }
            subDirty = false;
        }
    }
    protected boolean subDirty = true;
    public void animateMoveTo(int tr, int tc)
    {
        double half = GameConstants.PIECE_CELL_HALF_OFFSET;
        Vec2 target = new Vec2((int) ChessBoardNode.cellCenterX(tc) - (int) half, (int) ChessBoardNode.cellCenterY(tr) - (int) half);
        Vec2 screen = getPosition().add(getVisualOffset());
        removeAnimationsOfType(VecTween.class);
        setPosition(target);
        setVisualOffset(screen.sub(target));
        addAnimation(new VecTween(this::getVisualOffset, this::setVisualOffset, new Vec2(0, 0), GameConstants.PIECE_MOVE_ANIMATION_FRAMES).by(EasingCurve.EASE_OUT_DAMPED));
    }
    public void updateStateFor(MouseAction event)
    {
        if (control.applyMouseAction(event.action()))
        {
            subDirty = true;
            refreshGlow();
        }
    }

}
