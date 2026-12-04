package framework.widget;

import framework.EasingCurve;
import framework.Element;
import framework.Focusable;
import framework.KeyInputable;
import framework.MouseAction;
import framework.MouseActionType;
import framework.Node;
import framework.Vec2;
import framework.ThemePalette;
import framework.ValueTween;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
public final class TextBoxNode extends Button implements KeyInputable, Focusable
{
    private static final int TEXT_X = 10;
    private static final int TEXT_Y = 20;
    private static final int MASK_SPAN = 120;
    private static final long MASK_FADE = 12;
    private static FontMetrics metrics;
    private final Node maskNode = new Node();
    public TextBoxNode()
    {
        maskNode.setSize(new Vec2(0, 0));
        subNode.addChild(maskNode);
    }

    List<Consumer<Character>> enterReaction = new ArrayList<>();
        public void addKeyReaction(Consumer<Character> key)
        {
            enterReaction.add(key);
        }
        public void handleKeyTyped(Character key)
        {
            for (Consumer<Character> reaction : enterReaction)
            {
                reaction.accept(key);
            }
        }

    private String inputText = ""; public String getInputText() { return inputText; }
        public void handleKeyInput(Character key)
        {
            if(!Character.isISOControl(key))
            {
                int cursor = TEXT_X + fontMetrics().stringWidth(inputText);
                inputText += (char)key;
                subDirty = true;
                rebuildStateElements();
                playMaskFade(cursor);
            }
            else if(key == '\b')
            {
                if(inputText.length() == 0)
                    return;
                inputText = inputText.substring(0, inputText.length() - 1);
                subDirty = true;
                rebuildStateElements();
                refreshMask(TEXT_X + fontMetrics().stringWidth(inputText));
            }
            else if(key == '\n')
            {
                handleKeyTyped('\n');
            }
        }
    /** Function: 只在 subDirty 为真时重建, 输入内容变化时由 handleKeyInput 主动置脏
     *  <p>Caller: Button.update (每帧) / handleKeyInput */
    @Override
    protected void rebuildStateElements()
    {
        if (!subDirty)
        {
            return;
        }
        subNode.clearElements();
        subNode.addElement(subElements[state.getCode()]);
        if (inputText.length() > 0)
        {
            subNode.addElement(new TextElement(new TextLayout(inputText, new Vec2(TEXT_X, TEXT_Y), true), 0));
        }
        subDirty = false;
    }

    private void refreshMask(int cursor)
    {
        int limit = (int)getSize().x();
        maskNode.clearElements();
        if (cursor >= limit)
        {
            return;
        }
        int right = Math.min(cursor + MASK_SPAN, limit);
        maskNode.addElement(new MaskElement(new java.awt.geom.Rectangle2D.Double(cursor, 2, right - cursor, getSize().y() - 4)));
    }

    private void playMaskFade(int cursor)
    {
        refreshMask(cursor);
        maskNode.removeAnimationsOfType(ValueTween.class);
        maskNode.setOpacity(1);
        maskNode.addAnimation(new ValueTween(maskNode::getOpacity, maskNode::setOpacity, 0, MASK_FADE).by(EasingCurve.EASE_OUT_QUAD));
    }

    private Color maskColor()
    {
        Color page = (Color)ThemePalette.getPaint(13);
        Color card = (Color)ThemePalette.getPaint(21);
        int boxKey = (state == ButtonState.HOVERED || state == ButtonState.FOCUSED) ? 23 : 22;
        Color box = (Color)ThemePalette.getPaint(boxKey);
        return blendOver(box, blendOver(card, page));
    }
    private static Color blendOver(Color top, Color bottom)
    {
        double a = top.getAlpha() / 255.0;
        return new Color((int)Math.round(top.getRed  () * a + bottom.getRed  () * (1 - a)),
                         (int)Math.round(top.getGreen() * a + bottom.getGreen() * (1 - a)),
                         (int)Math.round(top.getBlue () * a + bottom.getBlue () * (1 - a)));
    }
    /** Function: 蒙版必须和输入框底色完全同色, 纯白会在软白卡上看出一个方块
     *  <p>Caller: refreshMask */
    private final class MaskElement implements Element
    {
        private final Shape shape;
        MaskElement(Shape shape)
        {
            this.shape = shape;
        }
        public void paintSelf(Graphics2D g)
        {
            Color fill = maskColor();
            java.awt.geom.Rectangle2D box = shape.getBounds2D();
            Graphics2D g2 = (Graphics2D) g.create();
            try
            {
                g2.setPaint(new GradientPaint((float)box.getMinX(), 0, fill,
                    (float)box.getMaxX(), 0, new Color(fill.getRed(), fill.getGreen(), fill.getBlue(), 0)));
                g2.fill(shape);
            }
            finally
            {
                g2.dispose();
            }
        }
    }
    private static FontMetrics fontMetrics()
    {
        if (metrics == null)
        {
            BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setFont(ThemePalette.getFont(0));
            metrics = g.getFontMetrics();
            g.dispose();
        }
        return metrics;
    }

    @Override
    public void updateStateFor(MouseAction event)
    {
        if (state == ButtonState.FOCUSED)
            return;
        ButtonState Laststate = state;
        switch (event.action())
        {
            case MouseActionType.LEFT_PRESS:
                applyState(ButtonState.PRESSED);
                break;
            case MouseActionType.ENTER:
                applyState(ButtonState.HOVERED);
                break;
            case MouseActionType.LEFT_RELEASE:
                applyState(ButtonState.HOVERED);
                break;
            case MouseActionType.EXIT:
                applyState(ButtonState.NORMAL);
                break;
            case MouseActionType.NONE:
                return;
            default:
                return;
        }
        if(Laststate != state)
        {
            subDirty = true;
        }
        return;
    }
}
