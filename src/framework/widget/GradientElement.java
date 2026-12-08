package framework.widget;

import framework.Element;
import framework.GlassTheme;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.MultipleGradientPaint;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;

/**
 * Function: 渐变填充块 —— 在形状包围盒内做左上到右下的双色渐变, 用于强调按钮。
 * <p>与 {@link ShapeElement} 的区别: 填充是 {@link LinearGradientPaint}, 且渐变坐标按形状实际尺寸
 * 在 paint 时才算, 所以同一个实例可以挂到任意尺寸的节点上。
 * <p>亮度系数用于三态: 1.0 常态, 0.82 按下(压暗), 1.16 悬停(提亮)。
 */
public final class GradientElement implements Element
{
    private static final float[] FRACTIONS = {0f, 1f};
    private final Shape shape;
    private final Color from;
    private final Color to;
    private final Color edge;

    public GradientElement(Shape shape, Color from, Color to, Color edge)
    {
        this.shape = shape;
        this.from = from;
        this.to = to;
        this.edge = edge;
    }

    /** Function: 主按钮渐变 —— 蓝到紫, 按 brightness 提亮或压暗, 供三态复用。 */
    public static GradientElement primary(Shape shape, double brightness)
    {
        return new GradientElement(shape, scale(GlassTheme.BLUE, brightness), scale(GlassTheme.PURPLE, brightness), GlassTheme.BORDER_STRONG);
    }

    @Override
    public void paintSelf(Graphics2D g)
    {
        Rectangle2D bounds = shape.getBounds2D();
        if (bounds.getWidth() <= 0 || bounds.getHeight() <= 0)
        {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            LinearGradientPaint paint = new LinearGradientPaint(
                    (float) bounds.getX(), (float) bounds.getY(),
                    (float) (bounds.getX() + bounds.getWidth()), (float) (bounds.getY() + bounds.getHeight()),
                    FRACTIONS, new Color[]{from, to}, MultipleGradientPaint.CycleMethod.NO_CYCLE);
            g2.setPaint(paint);
            g2.fill(shape);
            if (edge != null)
            {
                g2.setPaint(edge);
                g2.setStroke(new java.awt.BasicStroke(1f));
                g2.draw(shape);
            }
        }
        finally
        {
            g2.dispose();
        }
    }

    private static Color scale(Color color, double factor)
    {
        int r = clamp((int) Math.round(color.getRed() * factor));
        int gr = clamp((int) Math.round(color.getGreen() * factor));
        int b = clamp((int) Math.round(color.getBlue() * factor));
        return new Color(r, gr, b, color.getAlpha());
    }

    private static int clamp(int value)
    {
        return Math.max(0, Math.min(255, value));
    }
}
