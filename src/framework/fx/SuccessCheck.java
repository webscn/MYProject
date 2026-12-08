package framework.fx;

import framework.OverlayAnimation;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;

/**
 * Function: 成功对勾 —— 圆圈轮廓先画出, 对勾随后一笔描出, 播完即停。
 * <p>颜色表按透明度档预建, 只复用同一个 Ellipse2D / Line2D 实例, 逐帧零分配。
 * Caller: GameScene 在终局胜利时挂到结果层。
 */
public final class SuccessCheck extends OverlayAnimation
{
    private static final int DURATION = 30;
    private static final int ALPHA_STEPS = 16;
    private static final float STROKE_WIDTH = 3.4f;
    private final double size;
    private final Color[] ringShades;
    private final Color[] markShades;
    private final Ellipse2D.Double circle = new Ellipse2D.Double();
    private final Line2D.Double segment = new Line2D.Double();

    public SuccessCheck(double size, Color tint)
    {
        if (size <= 0) throw new IllegalArgumentException("对勾尺寸必须为正");
        this.size = size;
        ringShades = new Color[ALPHA_STEPS];
        markShades = new Color[ALPHA_STEPS];
        for (int i = 0; i < ALPHA_STEPS; i++)
        {
            int alpha = Math.round(220 * (i + 1) / (float) ALPHA_STEPS);
            ringShades[i] = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), alpha);
            markShades[i] = new Color(250, 248, 240, alpha);
        }
        setEndByFrame(DURATION);
    }

    @Override
    protected void onFrame(int frameIndex)
    {
    }

    @Override
    public void overlay(Graphics2D g)
    {
        double t = Math.min(1.0, getFrameIndex() / (double) DURATION);
        if (t <= 0) return;
        int step = Math.min(ALPHA_STEPS - 1, (int) Math.round(t * (ALPHA_STEPS - 1)));
        double ringIn = Math.min(1.0, t / 0.55);
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setStroke(new BasicStroke(STROKE_WIDTH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (ringIn < 1.0)
            {
                layer.setColor(ringShades[step]);
                double arc = 360 * ringIn;
                circle.setFrame(-size / 2, -size / 2, size, size);
                layer.drawArc((int) Math.round(-size / 2), (int) Math.round(-size / 2),
                        (int) Math.round(size), (int) Math.round(size), 90, (int) -Math.round(arc));
                return;
            }
            layer.setColor(markShades[step]);
            drawCheck(layer, (t - 0.55) / 0.45);
        }
        finally
        {
            layer.dispose();
        }
    }

    private void drawCheck(Graphics2D layer, double progress)
    {
        double p = Math.max(0, Math.min(1, progress));
        double ax = -size * 0.22;
        double ay = 0;
        double bx = -size * 0.06;
        double by = size * 0.15;
        double cx = size * 0.24;
        double cy = -size * 0.16;
        double first = Math.hypot(bx - ax, by - ay);
        double second = Math.hypot(cx - bx, cy - by);
        double drawn = p * (first + second);
        if (drawn <= first)
        {
            double r = first == 0 ? 0 : drawn / first;
            segment.setLine(ax, ay, ax + (bx - ax) * r, ay + (by - ay) * r);
        }
        else
        {
            double r = second == 0 ? 0 : (drawn - first) / second;
            segment.setLine(bx, by, bx + (cx - bx) * r, by + (cy - by) * r);
            layer.draw(segment);
            segment.setLine(ax, ay, bx, by);
        }
        layer.draw(segment);
    }
}
