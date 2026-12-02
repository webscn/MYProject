import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.util.List;
import java.util.function.Supplier;
public final class GridRevealOverlay implements Animation
{
    private static final double RADIUS = 110;
    private static final float BASE_ALPHA = 0.16f;
    private static final double STEP = 1;
    private final Supplier<Pair> getter;
    private final int paintKey;
    private final double[] points;
    private final Color[] palette = new Color[256];
    private Easing easing;
    private boolean done; public boolean done(){return done; }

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

    public Animation by(Easing.EasingFunction function)
    {
        easing = new Easing(function);
        return this;
    }
    private Color color()
    {
        Paint paint = Theme.getPaint(paintKey);
        return paint instanceof Color c ? c : Color.GRAY;
    }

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

    public void tick()
    {
    }
    public void dispose() {}

    public void overlay(Graphics2D g)
    {
        Pair mouse = getter.get();
        if (mouse == null)
            return;
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            double radiusSquared = RADIUS * RADIUS;
            int count = points.length / 2;
            for (int i = 0; i < count; i++)
            {
                double dx = points[i * 2] - mouse.x();
                double dy = points[i * 2 + 1] - mouse.y();
                double distanceSquared = dx * dx + dy * dy;
                if (distanceSquared >= radiusSquared)
                    continue;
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
