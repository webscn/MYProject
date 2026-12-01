import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.util.List;
import java.util.function.Supplier;
public final class GridRevealOverlay implements Animation
{
    private static final double RADIUS = 110; // 光斑半径: 圈内按距离渐变, 圈外交给 LineElement 的底色
    private static final float BASE_ALPHA = 0.16f; // 与 LineElement 的静止底色保持一致
    private static final double STEP = 1; // 采样步长(px): 点阵密度等于像素密度
    private final Supplier<Pair> getter;
    private final int paintKey;
    private final double[] points; // x,y 交错: 全部网格线按 STEP 采样后的棋盘局部坐标
    private final Color[] palette = new Color[256]; // 预制同色不同 alpha: 每帧不为每个点 new Color
    private Easing easing;
    private boolean done; public boolean done(){return done; }
    /** Function: 构造揭示层（getter 读鼠标位置, 坐标为宿主局部坐标, 无鼠标时返回 null）
     *  <p>Caller: BoardNode 构造 */
    public GridRevealOverlay(Supplier<Pair> getter, List<Line2D> lines, int paintKey)
    {
        this.getter = getter;
        this.paintKey = paintKey;
        this.points = sample(lines);
        this.easing = new Easing(Easing.EASE_OUT_QUAD);
        Color color = color();
        for (int i = 0; i < palette.length; i++)
        {
            palette[i] = new Color(color.getRed(), color.getGreen(), color.getBlue(), i);
        }
    }
    /** Function: 换缓动曲线
     *  <p>Caller: 调用点链式 */
    public Animation by(Easing.EasingFunction function)
    {
        easing = new Easing(function);
        return this;
    }
    private Color color() // 只有一个真源: Theme 的 paintKey
    {
        Paint paint = Theme.getPaint(paintKey);
        return paint instanceof Color c ? c : Color.GRAY;
    }
    /** Function: 把线段切成等距采样点; 九宫斜线也照样采
     *  <p>Caller: 构造 */
    private static double[] sample(List<Line2D> lines)
    {
        int[] counts = new int[lines.size()];
        int total = 0;
        for (int i = 0; i < lines.size(); i++)
        {
            Line2D line = lines.get(i);
            counts[i] = (int) Math.ceil(line.getP1().distance(line.getP2()) / STEP) + 1;
            total += counts[i];
        }
        double[] result = new double[total * 2];
        int at = 0;
        for (int i = 0; i < lines.size(); i++)
        {
            Line2D line = lines.get(i);
            for (int s = 0; s < counts[i]; s++)
            {
                double t = counts[i] == 1 ? 0 : s / (double) (counts[i] - 1);
                result[at++] = line.getX1() + (line.getX2() - line.getX1()) * t;
                result[at++] = line.getY1() + (line.getY2() - line.getY1()) * t;
            }
        }
        return result;
    }
    /** Function: 无状态: 亮度完全由鼠标位置推出, 没有时间线
     *  <p>Caller: Animator.tick */
    public void tick()
    {
    }
    public void dispose() {}
    /** Function: 逐采样点画光斑: 到鼠标的距离决定这一点的 alpha, 圈外不画
     *  <p>Caller: Animator.overlayAnimations */
    public void overlay(Graphics2D g)
    {
        Pair mouse = getter.get(); // 检测层: null = 没有可用坐标, 整层不画
        if (mouse == null)
            return;
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF); // 1px 点开 AA 会被稀释成 4 个半透明像素
            double radiusSquared = RADIUS * RADIUS;
            int count = points.length / 2;
            for (int i = 0; i < count; i++)
            {
                double dx = points[i * 2] - mouse.x();
                double dy = points[i * 2 + 1] - mouse.y();
                double distanceSquared = dx * dx + dy * dy;
                if (distanceSquared >= radiusSquared)
                    continue; // 圈外跳过: 那一段交给 LineElement 的 0.16 底色
                double t = 1 - Math.sqrt(distanceSquared) / RADIUS;
                double alpha = BASE_ALPHA + (1 - BASE_ALPHA) * easing.ease(t);
                g2.setColor(palette[Math.min(255, (int) Math.round(alpha * 255))]);
                g2.fillRect((int) Math.floor(points[i * 2]), (int) Math.floor(points[i * 2 + 1]), 1, 1);
            }
        }
        finally
        {
            g2.dispose();
        }
    }
}
