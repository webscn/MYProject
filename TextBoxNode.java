import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
public final class TextBoxNode extends Button implements Inputable, Focusable
{
    private static final int TEXT_X = 10;
    private static final int TEXT_Y = 20;
    private static final int MASK_SPAN = 120;
    private static final long MASK_FADE = 12;
    private static FontMetrics metrics;
    private final Node maskNode = new Node();
    public TextBoxNode()
    {
        maskNode.setSize(new Pair(0, 0));
        subNode.addChildren(maskNode);
    }

    List<Consumer<Character>> enterReaction = new ArrayList<>();
        public void addKeyReaction(Consumer<Character> key)
        {
            enterReaction.add(key);
        }
        public void applyKeyAction(Character key)
        {
            for (Consumer<Character> reaction : enterReaction)
            {
                reaction.accept(key);
            }
        }

    private String inputText = ""; public String getInputText() { return inputText; }
        public void inputKey(Character key)
        {
            if(!Character.isISOControl(key))
            {
                int cursor = TEXT_X + metrics().stringWidth(inputText);
                inputText += (char)key;
                updateSubNode();
                playMaskFade(cursor);
            }
            else if(key == '\b')
            {
                if(inputText.length() == 0)
                    return;
                inputText = inputText.substring(0, inputText.length() - 1);
                updateSubNode();
                refreshMask(TEXT_X + metrics().stringWidth(inputText));
            }
            else if(key == '\n')
            {
                applyKeyAction('\n');
            }
        }
    @Override
    protected void updateSubNode()
    {
        subNode.clearElement();
        subNode.addElement(subElements[state.getCode()]);
        if (inputText.length() > 0)
        {
            subNode.addElement(new TextElement(new TextShape(inputText, new Pair(TEXT_X, TEXT_Y), true), 0));
        }
    }

    private void refreshMask(int cursor)
    {
        int limit = (int)size.x();
        maskNode.clearElement();
        if (cursor >= limit)
        {
            return;
        }
        int right = Math.min(cursor + MASK_SPAN, limit);
        maskNode.addElement(new MaskElement(new java.awt.geom.Rectangle2D.Double(cursor, 2, right - cursor, size.y() - 4)));
    }

    private void playMaskFade(int cursor)
    {
        refreshMask(cursor);
        maskNode.removeAnimation(Tween.class);
        maskNode.setVisualAlphaMul(1);
        maskNode.addAnimation(new Tween(maskNode::getVisualAlphaMul, maskNode::setVisualAlphaMul, 0, MASK_FADE).by(Easing.EASE_OUT_QUAD));
    }

    private Color maskColor()
    {
        Color page = (Color)Theme.getPaint(13);
        Color card = (Color)Theme.getPaint(21);
        int boxKey = (state == ButtonState.HOVERED || state == ButtonState.FOCUSED) ? 23 : 22;
        Color box = (Color)Theme.getPaint(boxKey);
        return over(box, over(card, page));
    }
    private static Color over(Color top, Color bottom)
    {
        double a = top.getAlpha() / 255.0;
        return new Color((int)Math.round(top.getRed() * a + bottom.getRed() * (1 - a)),
                         (int)Math.round(top.getGreen() * a + bottom.getGreen() * (1 - a)),
                         (int)Math.round(top.getBlue() * a + bottom.getBlue() * (1 - a)));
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
    private static FontMetrics metrics()
    {
        if (metrics == null)
        {
            BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setFont(Theme.getFont(0));
            metrics = g.getFontMetrics();
            g.dispose();
        }
        return metrics;
    }

    @Override
    public void changeState(MouseAction event)
    {
        if (state == ButtonState.FOCUSED)
            return;
        ButtonState Laststate = state;
        switch (event.action())
        {
            case MouseActionType.LPRESS:
                setState(ButtonState.PRESSED);
                break;
            case MouseActionType.ENTER:
                setState(ButtonState.HOVERED);
                break;
            case MouseActionType.LRELEASE:
                setState(ButtonState.HOVERED);
                break;
            case MouseActionType.EXIT:
                setState(ButtonState.NORMAL);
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
