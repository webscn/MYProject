package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;

/**
 * Function: 文字高亮 —— 一条半透明色块从文字左侧擦出并向右覆盖, 循环往复。
 * <p>色块宽度按正弦推进, 只复用同一个 Rectangle2D 实例, 逐帧零分配;
 * 叠在已有文字之上形成"荧光笔"质感。
 * Caller: MenuScene 副标题、SaveScene 选中行说明。
 */
public final class TextHighlight extends OverlayAnimation
{
    private static final int CYCLE = 90;
    private static final double PAD = 6;
    private final String text;
    private final Font font;
    private final double centerX;
    private final double baselineY;
    private final Color tint;
    private final Rectangle2D.Double block = new Rectangle2D.Double();
    private boolean active = true;
    private double textWidth = -1;

    public TextHighlight(String text, Font font, double centerX, double baselineY, Color tint)
    {
        this.text = text;
        this.font = font;
        this.centerX = centerX;
        this.baselineY = baselineY;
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
        if (!active || text.isEmpty()) return;
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setFont(font);
            FontMetrics metrics = layer.getFontMetrics();
            if (textWidth < 0)
                textWidth = metrics.stringWidth(text);
            double phase = (getFrameIndex() % CYCLE) / (double) CYCLE;
            double sweep = phase < 0.6 ? phase / 0.6 : (1 - phase) / 0.4;
            double left = centerX - textWidth / 2.0 - PAD;
            double height = metrics.getHeight() * 0.62;
            layer.setColor(tint);
            block.setRect(left, baselineY - height, (textWidth + PAD * 2) * sweep, height);
            layer.fill(block);
        }
        finally
        {
            layer.dispose();
        }
    }
}
