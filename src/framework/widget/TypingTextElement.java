package framework.widget;

import framework.Element;
import framework.ThemePalette;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.font.TextAttribute;
import java.text.AttributedString;

/**
 * Function: 输入框正文的单源绘制 —— 已确认文本与"正在淡入/淡出的尾字"合成一条
 * AttributedString, 一次 drawString 画完, 位置全交给 Java2D 排版。
 *
 * <p>旧实现把尾字拆到独立子节点再用字形 advance 手算 x, 量宽和绘制不同源时误差随文本
 * 长度累积; 这里没有手算, 尾字紧跟正文, 横向位置结构上不可能漂移。
 */
public final class TypingTextElement implements Element
{
    private final int paintKey;
    private final double insetX;
    private double boxHeight;

    private String text = "";
    private char tailChar;
    private double tailAlpha;

    public TypingTextElement(int paintKey, double insetX, double boxHeight)
    {
        this.paintKey = paintKey;
        this.insetX = insetX;
        this.boxHeight = boxHeight;
    }

    /** Function: 每帧刷新内容; 尾字为 0 表示没有待绘制字符。 */
    public void setContent(String text, char tailChar)
    {
        this.text = text == null ? "" : text;
        this.tailChar = tailChar;
        if (tailChar == 0)
        {
            this.tailAlpha = 0;
        }
    }

    /** Function: 尾字的透明度, 由淡入/淡出动画逐帧推上来。 */
    public void setTailAlpha(double tailAlpha)
    {
        this.tailAlpha = Math.max(0, Math.min(1, tailAlpha));
    }

    /** Function: 当前尾字透明度。 */
    public double getTailAlpha()
    {
        return tailAlpha;
    }

    /** Function: 当前尾字, 没有尾字时返回 0。 */
    public char getTailChar()
    {
        return tailChar;
    }

    /** Function: 让竖向居中跟随输入框实际高度(创建时高度可能还没设置)。 */
    public void setBoxHeight(double boxHeight)
    {
        this.boxHeight = boxHeight;
    }

    @Override
    public void paintSelf(Graphics2D g)
    {
        if (text.isEmpty() && tailChar == 0)
        {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            Font font = ThemePalette.getFont(paintKey);
            g2.setFont(font);
            FontMetrics fm = g2.getFontMetrics();
            Color base = asColor(ThemePalette.getPaint(paintKey));
            String all = tailChar == 0 ? text : text + tailChar;
            AttributedString attributed = new AttributedString(all);
            attributed.addAttribute(TextAttribute.FONT, font, 0, all.length());
            if (tailChar != 0)
            {
                attributed.addAttribute(TextAttribute.FOREGROUND,
                        withAlpha(base, tailAlpha), text.length(), all.length());
            }
            g2.setPaint(base);
            g2.drawString(attributed.getIterator(), (float) insetX,
                    (float) ((boxHeight + fm.getAscent() - fm.getDescent()) / 2.0));
        }
        finally
        {
            g2.dispose();
        }
    }

    private static Color asColor(Paint paint)
    {
        return paint instanceof Color color ? color : Color.BLACK;
    }

    private static Color withAlpha(Color color, double alpha)
    {
        double clamped = Math.max(0, Math.min(1, alpha));
        int a = (int) Math.round(color.getAlpha() * clamped);
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), a);
    }
}
