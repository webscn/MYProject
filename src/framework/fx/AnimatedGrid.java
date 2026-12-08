package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * Function: 动画网格背景 —— 一层细网格持续缓慢平移, 形成"数据流动"的底纹。
 * <p>只画线, 不建对象; 相位随帧推进, 每 frame 偏移 1 像素内, 因此不会出现跳格。
 * Caller: MenuScene 背景层可叠加在 AnimatedGradient 之上。
 */
public final class AnimatedGrid extends OverlayAnimation
{
    private static final double CELL = 46;
    private static final double SPEED = 0.35;
    private final Color tint;
    private boolean active = true;

    public AnimatedGrid(Color tint)
    {
        this.tint = tint;
    }

    /** Function: 显隐开关。 */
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
        java.awt.Rectangle clip = g.getClipBounds();
        int w = clip != null ? clip.width : 830;
        int h = clip != null ? clip.height : 700;
        double drift = (getFrameIndex() * SPEED) % CELL;
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setColor(tint);
            for (double x = -drift; x < w; x += CELL)
                layer.drawLine((int) Math.round(x), 0, (int) Math.round(x), h);
            for (double y = -drift; y < h; y += CELL)
                layer.drawLine(0, (int) Math.round(y), w, (int) Math.round(y));
        }
        finally
        {
            layer.dispose();
        }
    }
}
