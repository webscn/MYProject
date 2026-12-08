package framework.fx;

import framework.EasingCurve;
import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Function: 数字滚动 —— 文本里的第一段连续数字从 from 递增到 to, 其余字符原样显示。
 * <p>位数固定, 高位补零口径与目标值一致, 因此宽度不随滚动跳动;
 * 到位后转为轻微呼吸闪亮。逐帧只做 drawString, 不分配。
 * Caller: GameScene 步数提示、SaveScene 存档条数。
 */
public final class CounterRoll extends OverlayAnimation
{
    private static final int ROLL_FRAMES = 34;
    private static final int CYCLE = 80;
    private final String prefix;
    private final String suffix;
    private final Font font;
    private final double centerX;
    private final double baselineY;
    private final Color normal;
    private final Color peak;
    private final int fromValue;
    private final int toValue;
    private final int digitCount;
    private final char[] glyphs;

    public CounterRoll(String text, Font font, double centerX, double baselineY,
                       int fromValue, int toValue, Color normal, Color peak)
    {
        if (text == null || text.isEmpty()) throw new IllegalArgumentException("文字不能为空");
        int start = -1;
        int end = -1;
        for (int i = 0; i < text.length(); i++)
        {
            if (Character.isDigit(text.charAt(i)))
            {
                if (start < 0) start = i;
                end = i + 1;
            }
            else if (start >= 0)
            {
                break;
            }
        }
        if (start < 0) throw new IllegalArgumentException("文字中必须包含一段数字");
        this.prefix = text.substring(0, start);
        this.suffix = text.substring(end);
        this.digitCount = end - start;
        this.font = font;
        this.centerX = centerX;
        this.baselineY = baselineY;
        this.normal = normal;
        this.peak = peak;
        this.fromValue = fromValue;
        this.toValue = toValue;
        this.glyphs = new char[digitCount];
    }

    @Override
    protected void onFrame(int frameIndex)
    {
    }

    @Override
    public void overlay(Graphics2D g)
    {
        int elapsed = getFrameIndex();
        double progress = elapsed >= ROLL_FRAMES ? 1 : elapsed / (double) ROLL_FRAMES;
        double eased = EasingCurve.EASE_OUT_CUBIC.apply(progress);
        int value = (int) Math.round(fromValue + (toValue - fromValue) * eased);
        if (value < 0) value = 0;
        int cap = (int) Math.pow(10, digitCount) - 1;
        if (value > cap) value = cap;
        fillGlyphs(value);

        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            layer.setFont(font);
            FontMetrics metrics = layer.getFontMetrics();
            double width = metrics.stringWidth(prefix)
                    + metrics.charWidth('0') * digitCount
                    + metrics.stringWidth(suffix);
            double penX = centerX - width / 2.0;
            double flash = 1 - (elapsed % CYCLE) / 10.0;
            layer.setColor(normal);
            if (!prefix.isEmpty())
            {
                layer.drawString(prefix, (float) penX, (float) baselineY);
                penX += metrics.stringWidth(prefix);
            }
            layer.setColor(flash > 0.4 ? peak : normal);
            layer.drawChars(glyphs, 0, glyphs.length, (int) Math.round(penX), (int) Math.round(baselineY));
            penX += metrics.charWidth('0') * glyphs.length;
            layer.setColor(normal);
            if (!suffix.isEmpty())
                layer.drawString(suffix, (float) penX, (float) baselineY);
        }
        finally
        {
            layer.dispose();
        }
    }

    private void fillGlyphs(int value)
    {
        int modulus = 1;
        for (int i = 0; i < digitCount; i++) modulus *= 10;
        int rest = value % modulus;
        for (int i = digitCount - 1; i >= 0; i--)
        {
            modulus /= 10;
            int digit = modulus == 0 ? 0 : (rest / modulus) % 10;
            glyphs[i] = (char) ('0' + digit);
        }
    }
}
