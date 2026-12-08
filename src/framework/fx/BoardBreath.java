package framework.fx;

import framework.OverlayAnimation;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/**
 * Function: 棋盘边缘呼吸光 —— 棋盘外沿一圈描边以固定周期明暗呼吸, 永续播放, 给静态棋盘一点生命感。
 * 是 OverlayAnimation, 画在棋盘节点局部坐标; 颜色表预建, 逐帧零分配。
 * Caller: GameScene 在 boardNode 上挂一个, host 尺寸取 boardNode 尺寸。
 */
public final class BoardBreath extends OverlayAnimation
{
    private static final int ALPHA_STEPS = 20;
    private static final int PERIOD = 120;
    private static final float STROKE_WIDTH = 3f;
    private static final float ARC = 22f;
    private final int width;
    private final int height;
    private final Color[] shades;
    private final RoundRectangle2D.Double outline = new RoundRectangle2D.Double();

    public BoardBreath(int width, int height, Color tint)
    {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("呼吸光区域必须为正");
        if (tint == null) throw new IllegalArgumentException("呼吸光色调不能为空");
        this.width = width;
        this.height = height;
        shades = new Color[ALPHA_STEPS];
        for (int i = 0; i < ALPHA_STEPS; i++)
        {
            int alpha = Math.round(85 * (i + 1) / (float) ALPHA_STEPS);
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
            float inset = STROKE_WIDTH;
            layer.setStroke(new BasicStroke(STROKE_WIDTH));
            layer.setColor(shades[step]);
            outline.setRoundRect(inset, inset, width - inset * 2, height - inset * 2, ARC, ARC);
            layer.draw(outline);
        }
        finally
        {
            layer.dispose();
        }
    }
}
