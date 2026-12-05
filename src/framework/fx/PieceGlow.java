package framework.fx;

import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint.CycleMethod;
import java.awt.Paint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;

/**
 * Function: 棋子外圈的一层泛光 —— 只在圆盘之外晕开, 盘心保持透明, 不会盖住棋子上的字。
 * <p>它只有「光」, 没有描边环: 悬停时浅淡, 选中时更亮并带极轻的呼吸。
 * <p>是 {@link OverlayAnimation}: 不进 {@code elements}, 所以<b>不改变命中区域</b>
 * (棋子按元素形状命中, 若用 ShapeElement 做大椭圆, 点击区会跟着变大)。
 * <p>强度由外部通过 {@link #setTargetStrength(double)} 设定, 每帧缓动逼近。
 * <p>性能: 泛光 Paint 按强度档位预建, 逐帧零分配。
 * <p>Caller: {@code ChessPieceNode} 构造时 {@code addAnimation(new PieceGlow(...))}。
 */
public final class PieceGlow extends OverlayAnimation
{
    /** Function: 泛光的径向分布 —— 前 52% 完全透明(盘心), 74% 处最亮, 到边缘自然消散。 */
    private static final float[] HALO_FRACTIONS = { 0f, 0.52f, 0.74f, 1f };
    /** Function: 强度档位数。 */
    private static final int STRENGTH_STEPS = 20;
    /** Function: 满强度下的峰值透明度。 */
    private static final int MAX_HALO_ALPHA = 150;
    /** Function: 缓动系数 —— 每帧向目标靠拢的比例, 约 8 帧到位。 */
    private static final double SMOOTHING = 0.28;
    /** Function: 低于该强度视为完全熄灭, 直接跳过绘制。 */
    private static final double VISIBLE_THRESHOLD = 0.02;
    /** Function: 超过该强度才开始呼吸, 用来让「选中」比「悬停」多一点存在感。 */
    private static final double BREATHE_THRESHOLD = 0.9;
    private final Paint[] haloPaints;
    private final Ellipse2D.Double haloShape;
    private double targetStrength;
    private double currentStrength;
    private double breathePhase;
    /**
     * Function: 构造一层与棋子等大的泛光。
     * @param diameter 棋子直径, 必须为正
     * @param tint 泛光色调
     */
    public PieceGlow(double diameter, Color tint)
    {
        if (diameter <= 0)
            throw new IllegalArgumentException("棋子直径必须为正: " + diameter);
        if (tint == null)
            throw new IllegalArgumentException("泛光色调不能为空");
        double center = diameter / 2;
        double haloRadius = diameter * 0.86;
        this.haloPaints = buildHaloPaints(tint, (float) center, (float) haloRadius);
        this.haloShape = new Ellipse2D.Double(center - haloRadius, center - haloRadius, haloRadius * 2, haloRadius * 2);
    }
    /** Function: 预建各强度档的径向渐变 —— 每档只改峰值透明度, 运行时直接取用。 */
    private static Paint[] buildHaloPaints(Color tint, float center, float radius)
    {
        Paint[] table = new Paint[STRENGTH_STEPS];
        Color clear = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 0);
        Color[] colors = { clear, clear, clear, clear };
        for (int step = 0; step < STRENGTH_STEPS; step++)
        {
            int alpha = Math.round(MAX_HALO_ALPHA * (step + 1) / (float) STRENGTH_STEPS);
            colors[2] = new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), alpha);
            table[step] = new RadialGradientPaint(
                    center, center, radius,
                    HALO_FRACTIONS,
                    colors.clone(),
                    CycleMethod.NO_CYCLE);
        }
        return table;
    }
    /**
     * Function: 设定目标强度 —— 0 熄灭, 0.5 悬停, 1.0 选中。
     * @param strength 0~1, 超出范围会被钳制, NaN 被忽略
     */
    public void setTargetStrength(double strength)
    {
        if (Double.isNaN(strength))
            return;
        targetStrength = Math.max(0, Math.min(1, strength));
    }
    /** Function: 当前强度(0~1), 供调用方判断缓动是否到位。 */
    public double getCurrentStrength()
    {
        return currentStrength;
    }
    /** Function: 每帧向目标强度缓动; 选中附近时推进呼吸相位。 */
    @Override
    protected void onFrame(int frameIndex)
    {
        double delta = targetStrength - currentStrength;
        if (Math.abs(delta) < 0.004)
            currentStrength = targetStrength;
        else
            currentStrength += delta * SMOOTHING;
        if (currentStrength > BREATHE_THRESHOLD)
            breathePhase += 0.05;
    }
    /** Function: 画泛光 —— 选中时亮度在 92%~100% 之间极轻地起伏。 */
    @Override
    public void overlay(Graphics2D g)
    {
        if (currentStrength <= VISIBLE_THRESHOLD)
            return;
        double pulse = currentStrength > BREATHE_THRESHOLD ? 0.92 + 0.08 * Math.sin(breathePhase) : 1.0;
        int step = Math.min(STRENGTH_STEPS - 1, (int) Math.round(currentStrength * pulse * (STRENGTH_STEPS - 1)));
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            layer.setPaint(haloPaints[step]);
            layer.fill(haloShape);
        }
        finally
        {
            layer.dispose();
        }
    }
}
