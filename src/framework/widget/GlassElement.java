package framework.widget;

import framework.Element;
import framework.GlassTheme;
import framework.ThemePalette;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Paint;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;

/**
 * Function: 一块玻璃面板 —— 半透明白填充 + 1px 亮边 + 顶部一道自上而下的高光。
 * 这是替代实色 {@link ShapeElement} 的界面外壳, 让背景渐变能透上来。
 * <p>三件套缺一不可: 低 alpha 填充给"透", 亮边给"玻璃厚度", 顶部高光给"折射"。
 * 真实 backdrop-filter 模糊 Java2D 做不到, 所以用极低 alpha 近似。
 */
public final class GlassElement implements Element
{
    private static final float[] HIGHLIGHT_FRACTIONS = {0f, 0.42f, 1f};
    private final Shape shape;
    private final Paint fill;
    private final Color highlight;
    private final float borderWidth;
    private final Color border;

    /** Function: 用默认玻璃参数造一块 —— 内层圆角 20, 填充 key 38, 描边 key 40。 */
    public GlassElement(int width, int height, int radius)
    {
        this(new RoundRectangle2D.Double(0, 0, width, height, radius, radius),
                ThemePalette.getPaint(GlassTheme.KEY_FILL),
                new Color(255, 255, 255, 26),
                ThemePalette.getPaint(GlassTheme.KEY_BORDER),
                1f,
                width,
                height);
    }

    public GlassElement(Shape shape, Paint fill, Color highlight, Paint border, float borderWidth, int width, int height)
    {
        this.shape = shape;
        this.fill = fill;
        this.highlight = highlight;
        this.borderWidth = borderWidth;
        this.border = border instanceof Color color ? color : new Color(255, 255, 255, 46);
    }

    @Override
    public void paintSelf(Graphics2D g)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            g2.setPaint(fill);
            g2.fill(shape);
            if (highlight != null && shape.getBounds2D().getHeight() > 4)
            {
                paintHighlight(g2);
            }
            if (border != null && borderWidth > 0)
            {
                g2.setPaint(border);
                g2.setStroke(new java.awt.BasicStroke(borderWidth));
                g2.draw(shape);
            }
        }
        finally
        {
            g2.dispose();
        }
    }

    /** Function: 顶部高光 —— 上半截从白到透明, 模拟光在弧面上的漫反射。 */
    private void paintHighlight(Graphics2D g2)
    {
        java.awt.geom.Rectangle2D bounds = shape.getBounds2D();
        double h = Math.max(6, bounds.getHeight() * 0.45);
        LinearGradientPaint sweep = new LinearGradientPaint(
                (float) bounds.getX(), (float) bounds.getY(),
                (float) bounds.getX(), (float) (bounds.getY() + h),
                HIGHLIGHT_FRACTIONS,
                new Color[]{highlight, new Color(highlight.getRed(), highlight.getGreen(), highlight.getBlue(), 0), new Color(highlight.getRed(), highlight.getGreen(), highlight.getBlue(), 0)});
        Shape old = g2.getClip();
        g2.clip(shape);
        g2.setPaint(sweep);
        g2.fill(shape);
        g2.setClip(old);
    }
}
