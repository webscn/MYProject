import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
public class LineElement implements Element
{
    private static final float BASE_ALPHA = 0.16f; // 极淡底色: 棋盘线常态几乎不可见
    private final Line2D line;
    private final int paintKey;
    private final float strokeWidth;
    private final float baseAlpha; // 常态透明度: 棋盘线 0.16, 卡片描边传 1 (沙色本身已带浓度)
    private float reveal = 0; // 0=只有底色 1=全亮: 由 BoardNode 按鼠标距离写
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
    /** Function: 一条不随鼠标变化的实线(卡片描边): baseAlpha 拉满, 浓度交给 paintKey 的 alpha
     *  <p>Caller: GameSystem.addCardBorder */
    public static LineElement solid(double x1, double y1, double x2, double y2, int paintKey, float strokeWidth)
    {
        return new LineElement(x1, y1, x2, y2, paintKey, strokeWidth, 1f);
    }
    public Line2D getLine() { return line; }
    public float getReveal() { return reveal; }
    public void setReveal(float reveal)
    {
        this.reveal = Math.max(0, Math.min(1, reveal)); // 夹紧: 越界进 AlphaComposite 会抛异常
    }
    public void paintSelf(Graphics2D g)
    {
        if (paintKey == -1) // 同 ShapeElement: 熄灯色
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
            g2.setPaint(Theme.getPaint(paintKey));
            g2.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); // 圆头: 格点交汇不缺口
            g2.draw(line); // 线必须 draw, fill 零面积不出墨
        }
        finally
        {
            g2.dispose();
        }
    }
}
