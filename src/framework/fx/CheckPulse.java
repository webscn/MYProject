package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;

/**
 * Function: 将军警示脉冲 —— 将/帅棋子背后的一圈红晕以固定周期明暗呼吸, 永续播放。
 * 是 OverlayAnimation, 不进 elements, 不改命中区; 用环形 Area 只画外圈不糊住棋子, 颜色表预建。
 * 外部用 {@link #setActive(boolean)} 控制是否显示, 关闭时跳过绘制但相位继续。
 * Caller: GameScene 每次走子后按 Rules.isChecked 结果, 对双方将帅节点切换 active。
 */
public final class CheckPulse extends OverlayAnimation
{
    private static final int ALPHA_STEPS = 20;
    private static final int PERIOD = 48;
    private static final double INNER_RATIO = 0.72;
    private final double diameter;
    private final Color[] shades;
    private final Area ring = new Area();
    private final Ellipse2D.Double outer = new Ellipse2D.Double();
    private final Ellipse2D.Double inner = new Ellipse2D.Double();
    private boolean active;

    public CheckPulse(double diameter)
    {
        if (diameter <= 0) throw new IllegalArgumentException("警示环直径必须为正");
        this.diameter = diameter;
        shades = new Color[ALPHA_STEPS];
        for (int i = 0; i < ALPHA_STEPS; i++)
        {
            int alpha = Math.round(150 * (i + 1) / (float) ALPHA_STEPS);
            shades[i] = new Color(220, 60, 50, alpha);
        }
    }

    /** Function: 是否显示将军警示环; 只影响绘制, 不重置相位。 */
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
        double phase = (getFrameIndex() % PERIOD) / (double) PERIOD;
        double wave = (1 - Math.cos(phase * Math.PI * 2)) / 2;
        int step = Math.min(ALPHA_STEPS - 1, (int) Math.round(wave * (ALPHA_STEPS - 1)));
        double scale = 1 + wave * 0.12;
        double outerD = diameter * scale;
        double innerD = outerD * INNER_RATIO;
        double off = (diameter - outerD) / 2.0;
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setColor(shades[step]);
            outer.setFrame(off, off, outerD, outerD);
            inner.setFrame(off + (outerD - innerD) / 2.0, off + (outerD - innerD) / 2.0, innerD, innerD);
            ring.reset();
            ring.add(new Area(outer));
            ring.subtract(new Area(inner));
            layer.fill(ring);
        }
        finally
        {
            layer.dispose();
        }
    }
}
