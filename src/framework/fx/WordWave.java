package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Function: 文字波浪 —— 逐字按正弦相位上下浮动并明暗呼吸, 永续播放。
 * <p>字宽只在首帧量一次, 之后用 drawChars 直接取字符, 逐帧零分配。
 * 坐标系是宿主局部坐标, 基线由调用方给出。
 * Caller: MenuScene / LoginScene 标题可叠加在 ShimmerSweep 之上。
 */
public final class WordWave extends OverlayAnimation
{
    private static final double AMPLITUDE = 5;
    private static final double SPEED = 0.13;
    private static final double SPREAD = 0.55;
    private static final int ALPHA_STEPS = 16;
    private final char[] glyphs;
    private final Font font;
    private final double centerX;
    private final double baselineY;
    private final double[] glyphX;
    private final Color[] shades;
    private boolean measured;
    private boolean active = true;

    public WordWave(String text, Font font, double centerX, double baselineY, Color tint)
    {
        this.glyphs = text.toCharArray();
        this.font = font;
        this.centerX = centerX;
        this.baselineY = baselineY;
        this.glyphX = new double[glyphs.length];
        shades = new Color[ALPHA_STEPS];
        for (int i = 0; i < ALPHA_STEPS; i++)
        {
            int alpha = 160 + Math.round(90 * (i + 1) / (float) ALPHA_STEPS);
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
        if (!active || glyphs.length == 0) return;
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            layer.setFont(font);
            if (!measured)
            {
                measure(layer.getFontMetrics());
                measured = true;
            }
            int base = getFrameIndex();
            for (int i = 0; i < glyphs.length; i++)
            {
                double phase = base * SPEED - i * SPREAD;
                double offsetY = Math.sin(phase) * AMPLITUDE;
                int step = (int) Math.round(((1 + Math.sin(phase)) * 0.5) * (ALPHA_STEPS - 1));
                layer.setColor(shades[Math.min(ALPHA_STEPS - 1, Math.max(0, step))]);
                layer.drawChars(glyphs, i, 1, (int) Math.round(glyphX[i]), (int) Math.round(baselineY + offsetY));
            }
        }
        finally
        {
            layer.dispose();
        }
    }

    private void measure(FontMetrics metrics)
    {
        double width = 0;
        for (char glyph : glyphs)
            width += metrics.charWidth(glyph);
        double cursor = centerX - width / 2.0;
        for (int i = 0; i < glyphs.length; i++)
        {
            glyphX[i] = cursor;
            cursor += metrics.charWidth(glyphs[i]);
        }
    }

    /** Function: 给节点挂一条文字波浪并返回实例, 供调用方后续 setActive。 */
    public static WordWave decorate(framework.Node host, String text, Font font, double centerX, double baselineY, Color tint)
    {
        WordWave wave = new WordWave(text, font, centerX, baselineY, tint);
        host.addAnimation(wave);
        return wave;
    }
}
