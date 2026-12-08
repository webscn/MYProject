package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;

/**
 * Function: 悬停光斑 —— 鼠标悬停控件时四角各亮起一颗小星点并轻微呼吸, 永续播放。
 * 是 OverlayAnimation, 画在 host 节点局部坐标; 颜色表预建, 逐帧零分配。
 * 外部用 {@link #setActive(boolean)} 控制是否显示, 关闭时跳过绘制但相位继续。
 * Caller: MenuScene / LoginScene 在按钮节点上挂一个, 由鼠标进出切换 active。
 */
public final class HoverSpark extends OverlayAnimation
{
    private static final int ALPHA_STEPS = 16;
    private static final double DOT_RADIUS = 3;
    private final int width;
    private final int height;
    private final Color[] shades;
    private final Ellipse2D.Double dot = new Ellipse2D.Double();
    private boolean active;

    public HoverSpark(int width, int height, Color tint)
    {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("光斑区域必须为正");
        if (tint == null) throw new IllegalArgumentException("光斑色调不能为空");
        this.width = width;
        this.height = height;
        shades = new Color[ALPHA_STEPS];
        for (int i = 0; i < ALPHA_STEPS; i++)
        {
            int alpha = Math.round(200 * (i + 1) / (float) ALPHA_STEPS);
            shades[i] = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), alpha);
        }
    }

    /** Function: 是否显示悬停光斑; 只影响绘制, 不重置相位。 */
    public void setActive(boolean active)
    {
        this.active = active;
    }

    @Override
    protected void onFrame(int frameIndex)
    {
    }

    @Override
    public void overlay(Graphics2D g)
    {
        if (!active) return;
        double wave = (1 + Math.sin(getFrameIndex() * 0.12)) / 2;
        int step = Math.min(ALPHA_STEPS - 1, (int) Math.round(wave * (ALPHA_STEPS - 1)));
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setColor(shades[step]);
            double[][] corners =
            {
                {14, 14},
                {width - 14, 14},
                {14, height - 14},
                {width - 14, height - 14}
            };
            for (double[] c : corners)
            {
                dot.setFrame(c[0] - DOT_RADIUS, c[1] - DOT_RADIUS, DOT_RADIUS * 2, DOT_RADIUS * 2);
                layer.fill(dot);
            }
        }
        finally
        {
            layer.dispose();
        }
    }
}
