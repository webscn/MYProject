package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;

/**
 * Function: 落子拖尾 —— 棋子飞行途中身后留下的一串渐隐光点, 一次性播放。
 * 光点沿一条从起点到终点的直线按帧依次亮起再淡出, 全部颜色预建, 逐帧零分配。
 * Caller: GameScene 在走子时用起点/终点构造, 挂到落点的 host 节点。
 */
public final class LandTrail extends OverlayAnimation
{
    private static final int DURATION = 22;
    private static final int DOTS = 8;
    private static final int ALPHA_STEPS = 16;
    private static final double DOT_RADIUS = 5;
    private final double fromX, fromY, toX, toY;
    private final Color[] shades;
    private final Ellipse2D.Double dot = new Ellipse2D.Double();

    /**
     * @param fromX 起点相对 host 的 x
     * @param fromY 起点相对 host 的 y
     * @param toX 终点相对 host 的 x
     * @param toY 终点相对 host 的 y
     * @param tint 拖尾色调
     */
    public LandTrail(double fromX, double fromY, double toX, double toY, Color tint)
    {
        if (tint == null) throw new IllegalArgumentException("拖尾色调不能为空");
        this.fromX = fromX;
        this.fromY = fromY;
        this.toX = toX;
        this.toY = toY;
        shades = new Color[ALPHA_STEPS];
        for (int i = 0; i < ALPHA_STEPS; i++)
        {
            int alpha = Math.round(170 * (i + 1) / (float) ALPHA_STEPS);
            shades[i] = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), alpha);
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
        double head = Math.min(1.0, getFrameIndex() / (double) DURATION);
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (int i = 0; i < DOTS; i++)
            {
                double pos = i / (double) (DOTS - 1);
                if (pos > head) continue;
                double age = head - pos;
                int step = Math.min(ALPHA_STEPS - 1, (int) Math.round((1 - age) * (ALPHA_STEPS - 1)));
                layer.setColor(shades[step]);
                double x = fromX + (toX - fromX) * pos;
                double y = fromY + (toY - fromY) * pos;
                dot.setFrame(x - DOT_RADIUS, y - DOT_RADIUS, DOT_RADIUS * 2, DOT_RADIUS * 2);
                layer.fill(dot);
            }
        }
        finally
        {
            layer.dispose();
        }
    }
}
