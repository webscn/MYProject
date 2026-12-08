package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;

/**
 * Function: 星屑流光 —— 一小群光点沿横向缓慢漂移并明暗闪烁, 永续播放, 铺在标题卡片背景。
 * 是 OverlayAnimation, 画在 host 节点局部坐标; 位置与颜色表预建, 逐帧零分配。
 * Caller: MenuScene / LoginScene 在卡片背景节点上挂一个。
 */
public final class StarTrail extends OverlayAnimation
{
    private static final int STARS = 28;
    private static final int ALPHA_STEPS = 16;
    private final int width;
    private final int height;
    private final float[] xs, ys, speeds, phases;
    private final int[] colorIndexes;
    private final Color[][] shades;
    private final Ellipse2D.Double star = new Ellipse2D.Double();

    public StarTrail(int width, int height, Color[] palette)
    {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("星屑区域必须为正");
        if (palette == null || palette.length == 0) throw new IllegalArgumentException("星屑色调不能为空");
        this.width = width;
        this.height = height;
        java.util.Random random = new java.util.Random(0x57A2L);
        xs = new float[STARS];
        ys = new float[STARS];
        speeds = new float[STARS];
        phases = new float[STARS];
        colorIndexes = new int[STARS];
        for (int i = 0; i < STARS; i++)
        {
            xs[i] = random.nextFloat() * width;
            ys[i] = random.nextFloat() * height;
            speeds[i] = 0.2f + random.nextFloat() * 0.6f;
            phases[i] = random.nextFloat() * (float) Math.PI * 2;
            colorIndexes[i] = random.nextInt(palette.length);
        }
        shades = new Color[palette.length][ALPHA_STEPS];
        for (int c = 0; c < palette.length; c++)
        {
            for (int s = 0; s < ALPHA_STEPS; s++)
            {
                int alpha = Math.round(130 * (s + 1) / (float) ALPHA_STEPS);
                shades[c][s] = new Color(palette[c].getRed(), palette[c].getGreen(), palette[c].getBlue(), alpha);
            }
        }
    }

    @Override
    protected void onFrame(int frameIndex)
    {
    }

    @Override
    public void overlay(Graphics2D g)
    {
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (int i = 0; i < STARS; i++)
            {
                double x = (xs[i] + frameToSeconds() * speeds[i] * 40) % width;
                double y = ys[i];
                double twinkle = (1 + Math.sin(getFrameIndex() * 0.06 + phases[i])) / 2;
                int step = Math.min(ALPHA_STEPS - 1, (int) Math.round(twinkle * (ALPHA_STEPS - 1)));
                layer.setColor(shades[colorIndexes[i]][step]);
                double r = 1.5 + twinkle * 1.5;
                star.setFrame(x - r, y - r, r * 2, r * 2);
                layer.fill(star);
            }
        }
        finally
        {
            layer.dispose();
        }
    }

    private double frameToSeconds()
    {
        return getFrameIndex() / 100.0;
    }
}
