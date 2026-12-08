package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Function: 故障文字 —— 三层同字异色错位叠加, 每几帧随机偏移几像素, 模拟信号撕裂。
 * <p>只做离散跳变(无连续位移), 逐帧只做三次 drawString; 随机源固定种子便于复现。
 * 叠在已有文字之上使用, 本体保持可读。逐帧零分配: 复用同一个种子发生器。
 * Caller: MenuScene 标题、GameScene 结果文字。
 */
public final class GlitchText extends OverlayAnimation
{
    private static final int JUMP_PERIOD = 7;
    private final String text;
    private final Font font;
    private final double centerX;
    private final double baselineY;
    private final Color[] layers;
    private final java.util.Random random = new java.util.Random(0x9E3779B9L);
    private boolean active = true;
    private int offsetX;
    private int offsetY;

    public GlitchText(String text, Font font, double centerX, double baselineY, Color tint)
    {
        this.text = text;
        this.font = font;
        this.centerX = centerX;
        this.baselineY = baselineY;
        this.layers = new Color[]
        {
            new Color(255, 80, 90, 150),
            new Color(80, 200, 255, 150),
            new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 120)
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
        if (frameIndex % JUMP_PERIOD != 0) return;
        offsetX = random.nextInt(5) - 2;
        offsetY = random.nextInt(5) - 2;
    }

    @Override
    public void overlay(Graphics2D g)
    {
        if (!active || text.isEmpty()) return;
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            layer.setFont(font);
            FontMetrics metrics = layer.getFontMetrics();
            float base = (float) (centerX - metrics.stringWidth(text) / 2.0);
            layer.setColor(layers[0]);
            layer.drawString(text, base + offsetX, (float) baselineY + offsetY);
            layer.setColor(layers[1]);
            layer.drawString(text, base - offsetX, (float) baselineY - offsetY);
            layer.setColor(layers[2]);
            layer.drawString(text, base, (float) baselineY);
        }
        finally
        {
            layer.dispose();
        }
    }
}
