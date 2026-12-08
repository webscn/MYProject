package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * Function: 噪点纹理 —— 全屏稀疏噪点持续随机换位, 模拟胶片颗粒。
 * <p>固定种子 + 预建坐标数组, 每帧只改坐标、不分配; 点数按面积自动限流,
 * 默认 830x700 约 420 点, 远低于逐像素滤镜的开销。
 * Caller: MenuScene 背景层。
 */
public final class NoiseTexture extends OverlayAnimation
{
    private final int width;
    private final int height;
    private final int[] xs;
    private final int[] ys;
    private final Color[] shades;
    private final java.util.Random random = new java.util.Random(0x5EEDBEEFL);
    private boolean active = true;

    public NoiseTexture(int width, int height, int dots, Color tint)
    {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("噪点区域必须为正");
        this.width = width;
        this.height = height;
        this.xs = new int[dots];
        this.ys = new int[dots];
        this.shades = new Color[6];
        for (int i = 0; i < 6; i++)
        {
            int alpha = 12 + i * 9;
            shades[i] = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), alpha);
        }
        for (int i = 0; i < dots; i++)
        {
            xs[i] = random.nextInt(width);
            ys[i] = random.nextInt(height);
        }
    }

    /** Function: 显隐开关。 */
    public void setActive(boolean active)
    {
        this.active = active;
    }

    @Override
    protected void onFrame(int frameIndex)
    {
        if (!active || frameIndex % 2 != 0) return;
        int refresh = Math.min(xs.length, 40);
        for (int i = 0; i < refresh; i++)
        {
            int index = random.nextInt(xs.length);
            xs[index] = random.nextInt(width);
            ys[index] = random.nextInt(height);
        }
    }

    @Override
    public void overlay(Graphics2D g)
    {
        if (!active) return;
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            for (int i = 0; i < xs.length; i++)
            {
                layer.setColor(shades[i % shades.length]);
                layer.fillRect(xs[i], ys[i], 2, 2);
            }
        }
        finally
        {
            layer.dispose();
        }
    }
}
