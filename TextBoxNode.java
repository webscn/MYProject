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
    private static final int TEXT_X = 10;    // 文字左缘(框内局部坐标)
    private static final int TEXT_Y = 20;    // 40 高输入框的垂直中线
    private static final int MASK_SPAN = 120; // 蒙版横向跨度: 约两个汉字, 再往右也没字可盖
    private static final long MASK_FADE = 12; // 12 帧 ≈ 120ms: 比这更快的连打, 新字自动落在还没散尽的蒙版下
    private static FontMetrics metrics; // 字形度量: 框架没这个接口, 借一张 1×1 图取一次并缓存
    private final Node maskNode = new Node(); // 常驻尾端蒙版: 作为子节点才画在 element(文字) 之后
    public TextBoxNode()
    {
        maskNode.setSize(new Pair(0, 0)); // 纯绘制: 不占命中链位
        subNode.addChildren(maskNode);
    }

    //--------------------------------implements EventListener--------------------------------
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
    //---------------------------------implements Input--------------------------------
    private String inputText = ""; public String getInputText() { return inputText; }
        public void inputKey(Character key)
        {
            if(!Character.isISOControl(key))
            {
                int cursor = TEXT_X + metrics().stringWidth(inputText); // 旧长度的末尾 = 新字将要占的位置
                inputText += (char)key;
                updateSubNode();
                playMaskFade(cursor); // 蒙版从旧光标铺开, 正好盖住刚出现的那个字
            }
            else if(key == '\b')
            {
                if(inputText.length() == 0)
                    return;
                inputText = inputText.substring(0, inputText.length() - 1);
                updateSubNode();
                refreshMask(TEXT_X + metrics().stringWidth(inputText)); // 只挪蒙版位置, 不淡出: 删字是瞬时的, 那时底下已经没有字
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
        subNode.addElement(subElements[state.getCode()]);   // 背景层
        if (inputText.length() > 0)
        {
            subNode.addElement(new TextElement(new TextShape(inputText, new Pair(TEXT_X, TEXT_Y), true), 0)); // 左对齐: 锚点=左缘+垂直中线
        }
    }
    //----------------------------------尾端蒙版--------------------------------
    /** Function: 按给定光标位置重铺蒙版: 从光标到右缘, 底色→透明的水平渐变
     *  <p>Caller: inputKey / playMaskFade */
    private void refreshMask(int cursor)
    {
        int limit = (int)size.x();
        maskNode.clearElement();
        if (cursor >= limit)
        {
            return; // 满框: 没地方可盖
        }
        int right = Math.min(cursor + MASK_SPAN, limit);
        maskNode.addElement(new MaskElement(new java.awt.geom.Rectangle2D.Double(cursor, 2, right - cursor, size.y() - 4)));
    }
    /** Function: 每次输入重置蒙版透明度 1→0; 字符串是唯一真值, 蒙版只是临时涂改液
     *  <p>Caller: inputKey */
    private void playMaskFade(int cursor)
    {
        refreshMask(cursor);
        maskNode.removeAnimation(Tween.class); // 上一笔还没散完就再来一笔: 从当前值重来, 不跳
        maskNode.setVisualAlphaMul(1);
        maskNode.addAnimation(new Tween(maskNode::getVisualAlphaMul, maskNode::setVisualAlphaMul, 0, MASK_FADE).by(Easing.EASE_OUT_QUAD));
    }
    /** Function: 蒙版色 = 输入框当前底色叠在卡片、场景底上的**最终不透明色**
     *  半透明马赛克会盖不住下面的字(剩 8% 灰影), 所以三层洋葱一次算成不透明色再用
     *  <p>Caller: MaskElement */
    private Color maskColor()
    {
        Color page = (Color)Theme.getPaint(13); // 场景底衬
        Color card = (Color)Theme.getPaint(21); // 卡片软白
        int boxKey = (state == ButtonState.HOVERED || state == ButtonState.FOCUSED) ? 23 : 22; // 与 addTextBox 的五态同 key
        Color box = (Color)Theme.getPaint(boxKey);
        return over(box, over(card, page));
    }
    private static Color over(Color top, Color bottom) // src-over: top 压在 bottom 上的不透明结果
    {
        double a = top.getAlpha() / 255.0;
        return new Color((int)Math.round(top.getRed() * a + bottom.getRed() * (1 - a)),
                         (int)Math.round(top.getGreen() * a + bottom.getGreen() * (1 - a)),
                         (int)Math.round(top.getBlue() * a + bottom.getBlue() * (1 - a)));
    }
    /** Function: 蒙版必须和输入框底色完全同色, 纯白会在软白卡上看出一个方块
     *  <p>Caller: refreshMask */
    private final class MaskElement implements Element // 内部类: 要读 state 决定底色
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
            g.setFont(Theme.getFont(0)); // 与 TextElement 同一字体, 量出来的宽度才对得上画出来的字
            metrics = g.getFontMetrics();
            g.dispose();
        }
        return metrics;
    }
    //----------------------------------state--------------------------------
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
            case MouseActionType.NONE: // 同目标心跳: 保持现状, 否则 ENTER 的悬停态一帧就被抹掉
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
