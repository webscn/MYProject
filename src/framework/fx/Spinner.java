package framework.fx;

import framework.OverlayAnimation;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;

/**
 * Function: 加载旋转 —— 一段圆弧绕圆心匀速旋转, 长度做呼吸变化, 永续播放。
 * <p>颜色表预建, 只复用同一个 Arc2D 实例, 逐帧零分配。
 * Caller: SaveScene 读档、GameScene 等 AI 落子时挂到提示层。
 */
public final class Spinner extends OverlayAnimation
{
    private static final int ALPHA_STEPS = 12;
    private static final double SPEED = 0.16;
    private final double radius;
    private final float strokeWidth;
    private final Color[] shades;
    private final Arc2D.Double arc = new Arc2D.Double();
    private boolean active = true;

    public Spinner(double radius, float strokeWidth, Color tint)
    {
        if (radius <= 0) throw new IllegalArgumentException("旋转半径必须为正");
        this.radius = radius;
        this.strokeWidth = strokeWidth;
        shades = new Color[ALPHA_STEPS];
        for (int i = 0; i < ALPHA_STEPS; i++)
        {
            int alpha = Math.round(235 * (i + 1) / (float) ALPHA_STEPS);
            shades[i] = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), alpha);
        }
    }

    /** Function: 显隐开关; 关闭时跳过绘制, 相位继续推进。 */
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
        double stretch = (1 + Math.sin(getFrameIndex() * 0.09)) / 2;
        double extent = 24 + 96 * stretch;
        int step = Math.min(ALPHA_STEPS - 1, (int) Math.round(stretch * (ALPHA_STEPS - 1)));
        double start = getFrameIndex() * SPEED * 57.2958;
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            layer.setColor(shades[step]);
            arc.setArcByCenter(0, 0, radius, start, -extent, Arc2D.OPEN);
            layer.draw(arc);
            layer.setColor(new Color(255, 255, 255, 40));
            arc.setArcByCenter(0, 0, radius, 0, 360, Arc2D.OPEN);
            layer.draw(arc);
        }
        finally
        {
            layer.dispose();
        }
    }
}
