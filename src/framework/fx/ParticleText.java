package framework.fx;

import framework.EasingCurve;
import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;

/**
 * Function: 粒子文字 —— 若干光点从随机位置飞向文字轮廓上的采样点, 汇聚成字形。
 * <p>采样点来自字形的 PathIterator(只做折线采样), 汇聚后保留轻微呼吸;
 * 采样在构造时一次完成, 逐帧只推进位置, 不新建对象。
 * Caller: MenuScene 标题、GameScene 结果文字。
 */
public final class ParticleText extends OverlayAnimation
{
    private static final int CONVERGE_FRAMES = 46;
    private final int count;
    private final double[] startX;
    private final double[] startY;
    private final double[] targetX;
    private final double[] targetY;
    private final double[] phase;
    private final Color[] shades;
    private final double dotRadius;
    private final java.awt.geom.Ellipse2D.Double dot = new java.awt.geom.Ellipse2D.Double();
    private final java.util.Random random = new java.util.Random(0x7F4A7C15L);

    public ParticleText(String text, Font font, double centerX, double baselineY, int count, Color tint)
    {
        if (text == null || text.isEmpty()) throw new IllegalArgumentException("文字不能为空");
        if (count <= 0) throw new IllegalArgumentException("粒子数必须为正");
        this.count = count;
        this.startX = new double[count];
        this.startY = new double[count];
        this.targetX = new double[count];
        this.targetY = new double[count];
        this.phase = new double[count];
        this.shades = new Color[4];
        for (int i = 0; i < 4; i++)
        {
            int alpha = 120 + i * 40;
            shades[i] = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), Math.min(255, alpha));
        }
        this.dotRadius = Math.max(1.2, font.getSize2D() * 0.045);
        sampleTargets(text, font, centerX, baselineY);
        for (int i = 0; i < count; i++)
        {
            startX[i] = centerX + (random.nextDouble() - 0.5) * 320;
            startY[i] = baselineY + (random.nextDouble() - 0.5) * 220;
            phase[i] = random.nextDouble() * Math.PI * 2;
        }
    }

    private void sampleTargets(String text, Font font, double centerX, double baselineY)
    {
        java.awt.font.GlyphVector glyphs = font.createGlyphVector(
                new java.awt.font.FontRenderContext(null, true, true), text);
        java.awt.Shape outline = glyphs.getOutline(
                (float) (centerX - glyphs.getVisualBounds().getCenterX()),
                (float) (baselineY - glyphs.getVisualBounds().getCenterY() + glyphs.getVisualBounds().getHeight() / 2));
        PathIterator iterator = outline.getPathIterator(null, 1.5);
        double[] coords = new double[6];
        int written = 0;
        while (!iterator.isDone() && written < count)
        {
            int type = iterator.currentSegment(coords);
            if (type == PathIterator.SEG_MOVETO || type == PathIterator.SEG_LINETO)
            {
                targetX[written] = coords[0];
                targetY[written] = coords[1];
                written++;
            }
            iterator.next();
        }
        while (written < count)
        {
            targetX[written] = centerX + (random.nextDouble() - 0.5) * 120;
            targetY[written] = baselineY - random.nextDouble() * 40;
            written++;
        }
    }

    @Override
    protected void onFrame(int frameIndex)
    {
    }

    @Override
    public void overlay(Graphics2D g)
    {
        double progress = Math.min(1, getFrameIndex() / (double) CONVERGE_FRAMES);
        double eased = EasingCurve.EASE_OUT_CUBIC.apply(progress);
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double wobble = progress >= 1 ? Math.min(1.2, (getFrameIndex() - CONVERGE_FRAMES) * 0.004) : 0;
            for (int i = 0; i < count; i++)
            {
                double x = startX[i] + (targetX[i] - startX[i]) * eased;
                double y = startY[i] + (targetY[i] - startY[i]) * eased
                        + Math.sin(getFrameIndex() * 0.08 + phase[i]) * wobble;
                layer.setColor(shades[i % shades.length]);
                dot.setFrame(x - dotRadius, y - dotRadius, dotRadius * 2, dotRadius * 2);
                layer.fill(dot);
            }
        }
        finally
        {
            layer.dispose();
        }
    }

    /** Function: 计算文字中心便于外部对齐。 */
    public static Point2D.Double centerOf(String text, Font font, double centerX, double baselineY)
    {
        java.awt.font.GlyphVector glyphs = font.createGlyphVector(
                new java.awt.font.FontRenderContext(null, true, true), text);
        java.awt.geom.Rectangle2D bounds = glyphs.getVisualBounds();
        return new Point2D.Double(centerX, baselineY - bounds.getCenterY());
    }
}
