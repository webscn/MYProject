package chess;

import framework.Clickable;
import framework.EasingCurve;
import framework.Focusable;
import framework.MouseAction;
import framework.Node;
import framework.Vec2;
import framework.ThemePalette;
import framework.VecTween;
import framework.fx.PieceGlow;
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
        public ChessPieceNode(String glyph, boolean red)
        {
            super();
            redSide = red;
            double d = 52;
            setSize(new Vec2(d, d));
            setHitTestUsingElementShape(true);
            setAnchor(new Vec2(d / 2, d / 2));
            initSubElements(d);
            glow = new PieceGlow(d, red ? ThemePalette.SAND : ThemePalette.GREY_BLUE);
            addAnimation(glow);
            Node textNode = new Node();
            textNode.setSize(new Vec2(0, 0));
            textNode.setPosition(new Vec2(d / 2, d / 2));
            textNode.addElement(new TextElement(new TextLayout(glyph, new Vec2(0, 0)), 4));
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
                ? new Color[]{ new Color(0x77, 0x5D, 0x5E), ThemePalette.SAND, new Color(0xA6, 0x5A, 0x55) }
                : new Color[]{ new Color(0x3D, 0x4A, 0x5C), ThemePalette.GREY_BLUE, new Color(0x24, 0x30, 0x3F) };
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

        /** Function: 状态位到光晕强度的映射 —— 悬停轻亮, 按压更亮, 选中满亮(带呼吸环)。 */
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
            ShapeElement[] normal = new ShapeElement[]
            {
                new ShapeElement(new Ellipse2D.Double(2, 4, d, d), 7),
                new ShapeElement(new Ellipse2D.Double(0, 0, d, d), redSide ? 5 : 6)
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

    /**
     * Function: 把棋子滑到目标格。
     * @param tr 目标行
     * @param tc 目标列
     */
    public void animateMoveTo(int tr, int tc)
    {
        Vec2 target = new Vec2(ChessBoardNode.PAD + (int) ChessBoardNode.cellCenterX(tc) - 26, ChessBoardNode.PAD + (int) ChessBoardNode.cellCenterY(tr) - 26);
        Vec2 screen = getPosition().add(getVisualOffset());
        removeAnimationsOfType(VecTween.class);
        setPosition(target);
        setVisualOffset(screen.sub(target));
        addAnimation(new VecTween(this::getVisualOffset, this::setVisualOffset, new Vec2(0, 0), 20).by(EasingCurve.EASE_OUT_QUAD));
    }
    /** Function: 把指针事件翻译成状态位；选中位不受影响，悬停/按压照常更新。 */
    public void updateStateFor(MouseAction event)
    {
        if (control.applyMouseAction(event.action()))
        {
            subDirty = true;
            refreshGlow();
        }
    }

}
