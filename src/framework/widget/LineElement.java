package framework.widget;

import framework.Element;
import framework.ThemePalette;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
public class LineElement implements Element
{
    private static final float BASE_ALPHA = 0.16f;
    private final Line2D line;
    private final int paintKey;
    private final float strokeWidth;
    private final float baseAlpha;
    private float reveal = 0;
    public LineElement(double x1, double y1, double x2, double y2, int paintKey, float strokeWidth)
    {
        this(x1, y1, x2, y2, paintKey, strokeWidth, BASE_ALPHA);
    }
    public LineElement(double x1, double y1, double x2, double y2, int paintKey, float strokeWidth, float baseAlpha)
    {
        this.line = new Line2D.Double(x1, y1, x2, y2);
        this.paintKey = paintKey;
        this.strokeWidth = strokeWidth;
        this.baseAlpha = baseAlpha;
    }

    public static LineElement solid(double x1, double y1, double x2, double y2, int paintKey, float strokeWidth)
    {
        return new LineElement(x1, y1, x2, y2, paintKey, strokeWidth, 1f);
    }
    public Line2D getLine() { return line; }
    public float getReveal() { return reveal; }
    public void setReveal(float reveal)
    {
        this.reveal = Math.max(0, Math.min(1, reveal));
    }
    public void paintSelf(Graphics2D g)
    {
        if (paintKey == -1)
        {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            float alpha = this.baseAlpha + (1 - this.baseAlpha) * reveal;
            if (alpha < 1f)
            {
                g2.setComposite(java.awt.AlphaComposite.
                    getInstance(java.awt.AlphaComposite.SRC_OVER, alpha));
            }
            g2.setPaint(ThemePalette.getPaint(paintKey));
            g2.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(line);
        }
        finally
        {
            g2.dispose();
        }
    }
}
