package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;

/**
 * Function: 波浪背景 —— 两条相位不同的正弦水线在屏幕底部缓慢起伏。
 * <p>用 Path2D 每条线建一次、每帧 reset 后重填, 不产生新对象;
 * 颜色叠加成"水面渐层"的底纹层。
 * Caller: MenuScene 背景层、LoginScene 背景层。
 */
public final class WaveBackground extends OverlayAnimation
{
    private static final double SEGMENTS = 34;
    private static final double AMPLITUDE = 14;
    private static final double SPEED = 0.021;
    private final Color front;
    private final Color back;
    private final Path2D.Double frontPath = new Path2D.Double();
    private final Path2D.Double backPath = new Path2D.Double();
    private boolean active = true;

    public WaveBackground(Color front, Color back)
    {
        this.front = front;
        this.back = back;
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
        int base = h;
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            build(backPath, w, base, getFrameIndex() * 0.6, AMPLITUDE, 0.55);
            layer.setColor(front);
            layer.fill(backPath);
            build(frontPath, w, base, getFrameIndex(), AMPLITUDE * 1.6, 0.42);
            layer.setColor(back);
            layer.fill(frontPath);
        }
        finally
        {
            layer.dispose();
        }
    }

    private static void build(Path2D.Double path, int w, int base, double frame, double amplitude, double offsetRatio)
    {
        path.reset();
        path.moveTo(0, base);
        double step = w / SEGMENTS;
        for (int i = 0; i <= SEGMENTS; i++)
        {
            double x = i * step;
            double y = base - amplitude * offsetRatio * 10
                    - Math.sin(x * 0.012 + frame * SPEED) * amplitude;
            if (i == 0)
                path.lineTo(0, y);
            else
                path.lineTo(x, y);
        }
        path.lineTo(w, base);
        path.closePath();
    }
}
