package framework.fx;

import framework.EasingCurve;
import framework.OverlayAnimation;
import framework.Vec2;
import framework.ThemePalette;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.util.List;
import java.util.function.Supplier;

/**
 * Function: 棋盘网格线的鼠标揭示辉光——在鼠标附近的格点上按距离衰减画点。
 *
 * 这是永续动画(不设结束条件), 每帧读取鼠标位置实时绘制; 停止需由外部
 * {@code removeAnimations*} 移除, 或给实例 {@code setEndWhen} 一个条件。
 */
public final class GridRevealOverlay extends OverlayAnimation
{
    private static final double RADIUS = 110;
    private static final float BASE_ALPHA = 0.16f;
    private static final double STEP = 1;
    private final Supplier<Vec2> getter;
    private final int paintKey;
    private final double[] points;
    private final Color[] palette = new Color[256];
    private EasingCurve easing;

    public GridRevealOverlay(Supplier<Vec2> getter, List<Line2D> lines, int paintKey)
    {
        this.getter = getter;
        this.paintKey = paintKey;
        this.points = sample(lines);
        this.easing = new EasingCurve(EasingCurve.EASE_OUT_QUAD);
        Color color = color();
        for (int i = 0; i < palette.length; i++)
        {
            palette[i] = new Color(color.getRed(), color.getGreen(), color.getBlue(), i);
        }
    }

    public GridRevealOverlay by(EasingCurve.Curve function)
    {
        easing = new EasingCurve(function);
        return this;
    }

    /** Function: 纯绘制型动画, 每帧不改任何属性。 */
    @Override
    protected void onFrame(int frameIndex)
    {
    }

    private Color color()
    {
        Paint paint = ThemePalette.getPaint(paintKey);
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

    @Override
    public void overlay(Graphics2D g)
    {
        Vec2 mouse = getter.get();
        if (mouse == null) return;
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
                if (distanceSquared >= radiusSquared) continue;
                double t = 1 - Math.sqrt(distanceSquared) / RADIUS;
                double alpha = BASE_ALPHA + (1 - BASE_ALPHA) * easing.apply(t);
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
