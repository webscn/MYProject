package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;

/**
 * Function: 扫光 —— 一道半透明竖直光带匀速扫过标题/卡片, 永续播放。
 * 是 OverlayAnimation, 画在 host 节点局部坐标; 颜色表预建, 逐帧零分配。
 * Caller: MenuScene / LoginScene 在标题节点上挂一个, host 尺寸取标题节点尺寸。
 */
public final class ShimmerSweep extends OverlayAnimation
{
    private static final int ALPHA_STEPS = 16;
    private static final int PERIOD = 110;
    private static final int BAND_WIDTH = 40;
    private final int width;
    private final int height;
    private final Color[] shades;
    private final Rectangle2D.Double band = new Rectangle2D.Double();

    public ShimmerSweep(int width, int height, Color tint)
    {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("扫光区域必须为正");
        if (tint == null) throw new IllegalArgumentException("扫光色调不能为空");
        this.width = width;
        this.height = height;
        shades = new Color[ALPHA_STEPS];
        for (int i = 0; i < ALPHA_STEPS; i++)
        {
            int alpha = Math.round(90 * (i + 1) / (float) ALPHA_STEPS);
            shades[i] = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), alpha);
        }
    }

    @Override
    protected void onFrame(int frameIndex)
    {
    }

    @Override
    public void overlay(Graphics2D g)
    {
        double phase = (getFrameIndex() % PERIOD) / (double) PERIOD;
        double centerX = -BAND_WIDTH + phase * (width + BAND_WIDTH * 2);
        // 光带中段最亮, 两端淡出
        double edge = Math.min(centerX + BAND_WIDTH, width + BAND_WIDTH) - Math.max(centerX, 0);
        double visibility = Math.max(0, Math.min(1, edge / BAND_WIDTH));
        int step = Math.min(ALPHA_STEPS - 1, (int) Math.round(visibility * (ALPHA_STEPS - 1)));
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setColor(shades[step]);
            band.setFrame(centerX, 0, BAND_WIDTH, height);
            layer.fill(band);
        }
        finally
        {
            layer.dispose();
        }
    }
}
