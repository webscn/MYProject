package framework.fx;

import framework.OverlayAnimation;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;

/**
 * Function: 进度环 —— 一圈底环加一圈随进度增长的高亮弧, 播满即停。
 * <p>进度由帧数推进, 也可外部 {@link #setProgress(double)} 覆盖;
 * 只复用同一个 Arc2D 实例, 逐帧零分配。
 * Caller: SaveScene 读档进度、GameScene AI 思考指示。
 */
public final class ProgressRing extends OverlayAnimation
{
    private final int totalFrames;
    private final double radius;
    private final float strokeWidth;
    private final Color track;
    private final Color bar;
    private final Arc2D.Double arc = new Arc2D.Double();
    private double override = -1;
    private boolean active = true;

    public ProgressRing(int totalFrames, double radius, float strokeWidth, Color track, Color bar)
    {
        if (totalFrames <= 0) throw new IllegalArgumentException("总帧数必须为正");
        this.totalFrames = totalFrames;
        this.radius = radius;
        this.strokeWidth = strokeWidth;
        this.track = track;
        this.bar = bar;
        setEndByFrame(totalFrames);
    }

    /** Function: 常驻环 —— 不按帧自动结束, 进度只听 {@link #setProgress(double)} 与 {@link #setActive(boolean)}。 */
    public ProgressRing(double radius, float strokeWidth, Color track, Color bar)
    {
        this.totalFrames = 0;
        this.radius = radius;
        this.strokeWidth = strokeWidth;
        this.track = track;
        this.bar = bar;
    }

    /** Function: 手动指定进度 0~1; 传负数回到按帧自动推进。 */
    public void setProgress(double progress)
    {
        override = progress;
    }

    /** Function: 显隐开关, 常驻环用它当"正在思考"指示灯。 */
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
        if (!active)
        {
            return;
        }
        double progress = override >= 0 ? override : (totalFrames > 0 ? getFrameIndex() / (double) totalFrames : 0);
        progress = Math.max(0, Math.min(1, progress));
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            layer.setColor(track);
            arc.setArcByCenter(0, 0, radius, 0, 360, Arc2D.OPEN);
            layer.draw(arc);
            if (progress > 0)
            {
                layer.setColor(bar);
                arc.setArcByCenter(0, 0, radius, 90, -360 * progress, Arc2D.OPEN);
                layer.draw(arc);
            }
        }
        finally
        {
            layer.dispose();
        }
    }
}
