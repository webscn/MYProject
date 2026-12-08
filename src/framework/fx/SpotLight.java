package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.util.Objects;

/**
 * Function: 跟随指针的聚光灯 —— 以指针为中心点亮一团径向柔光, 指针离开即熄灭。
 * <p>永续 OverlayAnimation, 画在宿主节点局部坐标。渐变只在指针位移超过阈值时重建,
 * 静止时逐帧零分配; 外部用 {@link #setPointer(double, double)} 喂局部坐标,
 * {@link #setActive(boolean)} 控制显隐。
 * Caller: MenuScene 挂在背景桌面节点上, 由鼠标 NONE 事件喂坐标。
 */
public final class SpotLight extends OverlayAnimation
{
    private static final float[] FRACTIONS = {0f, 0.45f, 1f};
    private static final double REBUILD_DISTANCE = 1.5;
    private final double radius;
    private final Color[] halo;
    private RadialGradientPaint gradient;
    private double builtX = Double.NaN;
    private double builtY = Double.NaN;
    private double pointerX;
    private double pointerY;
    private boolean active;

    public SpotLight(double radius, Color tint, int peakAlpha)
    {
        if (radius <= 0) throw new IllegalArgumentException("光斑半径必须为正");
        this.radius = radius;
        this.halo = new Color[]
        {
            new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), peakAlpha),
            new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), peakAlpha / 4),
            new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 0)
        };
    }

    /** Function: 更新指针位置(宿主局部坐标); 供鼠标 NONE / ENTER 事件调用。 */
    public void setPointer(double localX, double localY)
    {
        pointerX = localX;
        pointerY = localY;
    }

    /** Function: 是否显示; 指针移出宿主范围时关闭, 相位与缓存不受影响。 */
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
        if (gradient == null
                || Math.abs(pointerX - builtX) > REBUILD_DISTANCE
                || Math.abs(pointerY - builtY) > REBUILD_DISTANCE)
        {
            gradient = new RadialGradientPaint((float) pointerX, (float) pointerY, (float) radius,
                    FRACTIONS, halo, MultipleGradientPaint.CycleMethod.NO_CYCLE);
            builtX = pointerX;
            builtY = pointerY;
        }
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setPaint(gradient);
            layer.fillOval((int) Math.round(pointerX - radius), (int) Math.round(pointerY - radius),
                    (int) Math.round(radius * 2), (int) Math.round(radius * 2));
        }
        finally
        {
            layer.dispose();
        }
    }

    @Override
    public void dispose()
    {
        gradient = null;
    }

    /** Function: 把聚光灯挂到目标节点并接管指针事件 —— 进入点亮、移动跟随、离开熄灭。 */
    public static SpotLight attachTo(framework.Node target, double radius, Color tint, int peakAlpha)
    {
        Objects.requireNonNull(target, "target");
        SpotLight lamp = new SpotLight(radius, tint, peakAlpha);
        target.addAnimation(lamp);
        if (!(target instanceof framework.Clickable clickable)) return lamp;
        clickable.addMouseReaction(action ->
        {
            switch (action.action())
            {
                case ENTER, NONE, LEFT_PRESS, LEFT_RELEASE, CLICK ->
                {
                    lamp.setPointer(action.localX(), action.localY());
                    lamp.setActive(true);
                }
                case EXIT ->
                {
                    lamp.setActive(false);
                }
                default ->
                {
                }
            }
        });
        return lamp;
    }
}
