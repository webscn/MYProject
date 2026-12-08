package framework.fx;

import framework.EasingCurve;
import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.util.Random;

/**
 * Function: 一次性爆散粒子, 把被吃掉的棋子炸成一团不规则的碎片。
 *
 * 每颗粒子独立随机会拿到角度、目标距离、寿命与缓动曲线, 因此不会整齐地排成一个圈:
 * 有近有远、有快有慢、有的先消失, 整体像被砸碎的碎片而不是水面涟漪。
 *
 * 与 {@link PieceGlow} 一样是 {@link OverlayAnimation}: 不进入 {@code elements},
 * 不会撑大棋子的命中区(棋子开了 byElementShape)。
 */
public final class ScatterBurst extends OverlayAnimation
{
    private static final int DURATION_FRAMES = 50;
    private static final int ALPHA_STEPS = 20;
    private static final int MAX_ALPHA = 120;
    private static final double PARTICLE_RADIUS_BASE = 9.5;
    private static final double FADE_CURVE = 1.25;
    private static final double START_RADIUS_MIN = 0.52;
    private static final double START_RADIUS_MAX = 0.79;
    private static final double GRAVITY_DROOP = 0.18;

    private final double[] angles;
    private final double[] starts;
    private final double[] targets;
    private final double[] radii;
    private final double[] lifetimes;
    private final int[] curveIndexes;
    private final int[] colorIndexes;
    private final Color[][] fadeTables;
    private final EasingCurve[] curves;
    private final Ellipse2D.Double particle = new Ellipse2D.Double();
    private final double maxRadius;

    /**
     * Function: 预铺好一团碎片, 每颗粒子的参数当场摇定。
     * @param maxRadius 最远粒子离中心的距离, 传棋子直径约 1.0~1.2 倍
     * @param count 粒子数
     * @param palette 参与混杂的色调, 至少 1 个; 随机分配, 不按顺序排队
     */
    public ScatterBurst(double maxRadius, int count, Color[] palette)
    {
        if (!(maxRadius > 0) || Double.isInfinite(maxRadius))
        {
            throw new IllegalArgumentException("爆散半径必须为正: " + maxRadius);
        }
        if (count <= 0)
        {
            throw new IllegalArgumentException("粒子数必须为正: " + count);
        }
        if (palette == null || palette.length == 0)
        {
            throw new IllegalArgumentException("粒子色调不能为空");
        }
        for (Color tint : palette)
        {
            if (tint == null)
            {
                throw new IllegalArgumentException("粒子色调不能含 null");
            }
        }
        this.maxRadius = maxRadius;
        curves = new EasingCurve[]{ new EasingCurve(EasingCurve.EASE_OUT_CUBIC), new EasingCurve(EasingCurve.EASE_OUT_QUART), new EasingCurve(EasingCurve.LINEAR) };
        Random random = new Random();
        angles = new double[count];
        starts = new double[count];
        targets = new double[count];
        radii = new double[count];
        lifetimes = new double[count];
        curveIndexes = new int[count];
        colorIndexes = new int[count];
        for (int i = 0; i < count; i++)
        {
            angles[i] = random.nextDouble() * Math.PI * 2;
            starts[i] = maxRadius * (START_RADIUS_MIN + random.nextDouble() * (START_RADIUS_MAX - START_RADIUS_MIN));
            double reach = Math.pow(random.nextDouble(), 1.5);
            targets[i] = maxRadius * (0.30 + 0.95 * reach);
            radii[i] = PARTICLE_RADIUS_BASE * (0.45 + random.nextDouble() * 1.05);
            lifetimes[i] = 0.55 + random.nextDouble() * 0.45;
            curveIndexes[i] = random.nextInt(curves.length);
            colorIndexes[i] = random.nextInt(palette.length);
        }
        fadeTables = new Color[palette.length][ALPHA_STEPS];
        for (int c = 0; c < palette.length; c++)
        {
            for (int step = 0; step < ALPHA_STEPS; step++)
            {
                int alpha = (int) Math.round(step / (double) (ALPHA_STEPS - 1) * MAX_ALPHA);
                fadeTables[c][step] = new Color(palette[c].getRed(), palette[c].getGreen(), palette[c].getBlue(), alpha);
            }
        }
        setEndByFrame(DURATION_FRAMES);
    }

    /** Function: 每帧不改变任何状态, 位置全在 overlay 里按进度实时算。 */
    @Override
    protected void onFrame(int frameIndex)
    {
    }

    @Override
    public void overlay(Graphics2D g)
    {
        double elapsed = Math.min(1.0, getFrameIndex() / (double) DURATION_FRAMES);
        for (int i = 0; i < angles.length; i++)
        {
            double progress = Math.min(1.0, elapsed / lifetimes[i]);
            double travel = curves[curveIndexes[i]].apply(progress);
            double distance = starts[i] + (targets[i] - starts[i]) * travel;
            double x = Math.cos(angles[i]) * distance;
            double y = Math.sin(angles[i]) * distance + maxRadius * GRAVITY_DROOP * progress * progress;
            double diameter = radii[i] * (1 - 0.35 * progress);
            double fade = Math.pow(1 - progress, FADE_CURVE);
            int step = (int) Math.round(fade * (ALPHA_STEPS - 1));
            particle.setFrame(x - diameter / 2, y - diameter / 2, diameter, diameter);
            g.setColor(fadeTables[colorIndexes[i]][step]);
            g.fill(particle);
        }
    }
}
