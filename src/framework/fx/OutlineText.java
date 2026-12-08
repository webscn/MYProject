package framework.fx;

import framework.OverlayAnimation;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;

/**
 * Function: 描边文字 —— 在文字外围再描一圈亮边, 文字本体不动, 描边粗细缓慢呼吸。
 * <p>只做描边, 不画实心字, 所以必须叠在已有文字之上使用; 逐帧只改 stroke, 零分配。
 * Caller: MenuScene 标题、GameScene 结果文字。
 */
public final class OutlineText extends OverlayAnimation
{
    private final Font font;
    private final String text;
    private final double centerX;
    private final double baselineY;
    private final Color tint;
    private final FontRenderContext frc = new FontRenderContext(null, true, true);
    private GlyphVector vector;
    private double lastStroke = -1;
    private boolean active = true;

    public OutlineText(String text, Font font, double centerX, double baselineY, Color tint)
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
            layer.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            layer.setFont(font);
            FontMetrics metrics = layer.getFontMetrics();
            if (vector == null)
                vector = font.createGlyphVector(frc, text);
            double width = metrics.stringWidth(text);
            double stroke = 1.1 + (1 + Math.sin(getFrameIndex() * 0.07)) * 0.5;
            layer.setColor(tint);
            layer.setStroke(new BasicStroke((float) stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Shape outline = vector.getOutline((float) (centerX - width / 2.0), (float) baselineY);
            layer.draw(outline);
            lastStroke = stroke;
        }
        finally
        {
            layer.dispose();
        }
    }
}
