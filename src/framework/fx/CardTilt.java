package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.MultipleGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/**
 * Function: 3D 倾斜光泽 —— 指针位置决定高光带的左右倾角, 模拟卡片受光转动。
 * <p>不真正做 3D 变换, 只把高光矩形按指针横向比例做斜向渐变并收窄,
 * 视觉近似"侧面看过去"的反光条; 指针不在卡片上时高光渐隐。
 * Caller: MenuScene 卡片、SaveScene 卡片、LoginScene 卡片。
 */
public final class CardTilt extends OverlayAnimation
{
    private static final float[] FRACTIONS = {0f, 0.55f, 1f};
    private final double width;
    private final double height;
    private final Color[] stops;
    private final RoundRectangle2D.Double plate = new RoundRectangle2D.Double();
    private boolean active = true;
    private double tilt = 0;
    private double strength = 0;

    public CardTilt(double width, double height, Color tint)
    {
        this.width = width;
        this.height = height;
        this.stops = new Color[]
        {
            new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 0),
            new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 46),
            new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 0)
        };
    }

    /** Function: 显隐开关。 */
    public void setActive(boolean active)
    {
        this.active = active;
    }

    /** Function: 写入指针的横向比例 -1~1 与纵向强度 0~1。 */
    public void setPointer(double ratio, boolean inside)
    {
        double target = Math.max(-1, Math.min(1, ratio));
        tilt += (target - tilt) * 0.18;
        strength += ((inside ? 1 : 0) - strength) * 0.12;
    }

    @Override
    protected void onFrame(int frameIndex)
    {
    }

    @Override
    public void overlay(Graphics2D g)
    {
        if (!active || strength < 0.01) return;
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float shift = (float) (tilt * width * 0.28);
            layer.setPaint(new LinearGradientPaint((float) (width * 0.12 + shift), 0f,
                    (float) (width * 0.88 + shift), (float) height,
                    FRACTIONS, alphaAdjusted(), MultipleGradientPaint.CycleMethod.REFLECT));
            plate.setRoundRect(0, 0, width, height, 12, 12);
            layer.setComposite(java.awt.AlphaComposite.SrcOver);
            layer.fill(plate);
        }
        finally
        {
            layer.dispose();
        }
    }

    private Color[] alphaAdjusted()
    {
        if (strength > 0.99) return stops;
        Color[] scaled = new Color[stops.length];
        for (int i = 0; i < stops.length; i++)
        {
            scaled[i] = new Color(stops[i].getRed(), stops[i].getGreen(), stops[i].getBlue(),
                    (int) Math.round(stops[i].getAlpha() * strength));
        }
        return scaled;
    }
}
