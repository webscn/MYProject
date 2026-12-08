package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.MultipleGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;

/**
 * Function: 动画渐变背景 —— 一段多色线性渐变沿屏幕缓慢平移, 永续播放。
 * <p>渐变每帧重算一次(参数必须每帧变), 但只创建一个 paint 对象、不建中间数组;
 * 角度固定为水平, 三色等距。费用主要来自 fillRect 的像素混合。
 * Caller: MenuScene 背景层、LoginScene 背景层。
 */
public final class AnimatedGradient extends OverlayAnimation
{
    private static final float[] FRACTIONS = {0f, 0.25f, 0.5f, 0.75f, 1f};
    private static final double SPEED = 0.004;
    private final Color[] stops;
    private boolean active = true;

    public AnimatedGradient(Color first, Color second, Color third)
    {
        stops = new Color[]
        {
            new Color(first.getRed(), first.getGreen(), first.getBlue(), 120),
            new Color(second.getRed(), second.getGreen(), second.getBlue(), 165),
            new Color(third.getRed(), third.getGreen(), third.getBlue(), 120),
            new Color(second.getRed(), second.getGreen(), second.getBlue(), 165),
            new Color(first.getRed(), first.getGreen(), first.getBlue(), 120)
        };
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
        Rectangle clip = g.getClipBounds();
        int w = clip != null ? clip.width : 830;
        int h = clip != null ? clip.height : 700;
        float shift = (float) (Math.sin(getFrameIndex() * SPEED) * w * 0.4);
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setPaint(new LinearGradientPaint(-w + shift / 2f, 0f, w + shift, 0f,
                    FRACTIONS, stops, MultipleGradientPaint.CycleMethod.REFLECT));
            layer.fillRect(0, 0, w, h);
        }
        finally
        {
            layer.dispose();
        }
    }
}
