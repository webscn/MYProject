package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Function: 标题柔光 —— 标题文字背后的椭圆柔光以固定周期明暗呼吸, 永续播放。
 * 是 OverlayAnimation, 画在 host 节点局部坐标; 颜色表预建, 逐帧零分配。
 * Caller: MenuScene / LoginScene 在标题节点上挂一个, host 尺寸取标题节点尺寸。
 */
public final class TitleGlow extends OverlayAnimation
{
    private static final int ALPHA_STEPS = 20;
    private static final int PERIOD = 80;
    private final int width;
    private final int height;
    private final Color[] shades;

    public TitleGlow(int width, int height, Color tint)
    {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("柔光区域必须为正");
        if (tint == null) throw new IllegalArgumentException("柔光色调不能为空");
        this.width = width;
        this.height = height;
        shades = new Color[ALPHA_STEPS];
        for (int i = 0; i < ALPHA_STEPS; i++)
        {
            int alpha = Math.round(60 * (i + 1) / (float) ALPHA_STEPS);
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
        double wave = (1 - Math.cos(phase * Math.PI * 2)) / 2;
        int step = Math.min(ALPHA_STEPS - 1, (int) Math.round(wave * (ALPHA_STEPS - 1)));
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setColor(shades[step]);
            layer.fillOval(-width / 20, -height / 2, width + width / 10, height);
        }
        finally
        {
            layer.dispose();
        }
    }
}
