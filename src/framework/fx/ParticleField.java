package framework.fx;

import framework.OverlayAnimation;
import framework.ThemePalette;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Function: 缓慢上浮的尘埃粒子层 —— 铺在场景背景之上、内容之下, 给静态界面一层轻微的呼吸感。
 * <p>它是 {@link OverlayAnimation}: 不改任何节点的值, 只在 {@link #overlay(Graphics2D)} 里画;
 * 没有结束条件, 永续播放, 随场景销毁一起被回收。
 * <p>Caller: 场景组装时 {@code new ParticleField(830, 700, 90)} 后挂到一层透明 {@code Node} 上。
 * <p>性能: 粒子数 90 时每帧约 180 次椭圆填充; 颜色与形状对象全部预建, 逐帧零分配。
 */
public final class ParticleField extends OverlayAnimation
{
    /** Function: 单颗粒子的运动状态。 */
    private static final class Mote
    {
        double x;
        double y;
        double velocityX;
        double velocityY;
        double radius;
        double phase;
        double swayAmplitude;
        int tintIndex;
    }
    private final int width;
    private final int height;
    private final List<Mote> motes;
    private final Color[][] coreShades;
    private final Color[][] haloShades;
    private final Ellipse2D.Double scratchShape = new Ellipse2D.Double();
    /** Function: 亮度档位数 —— 16 档足够平滑, 且把逐帧 new Color 降到零。 */
    private static final int ALPHA_STEPS = 16;
    private static final int MAX_ALPHA = 142;
    /**
     * Function: 构造一个铺满给定区域的粒子层。
     * @param width 区域宽, 必须为正
     * @param height 区域高, 必须为正
     * @param count 粒子数, 必须为正
     */
    public ParticleField(int width, int height, int count)
    {
        this(width, height, count, ThemePalette.MOSS, ThemePalette.WOOD, ThemePalette.GREY_BLUE);
    }
    /**
     * Function: 构造一个使用指定色调的粒子层。
     * @param width 区域宽, 必须为正
     * @param height 区域高, 必须为正
     * @param count 粒子数, 必须为正
     * @param tints 粒子色调, 至少一个
     */
    public ParticleField(int width, int height, int count, Color... tints)
    {
        if (width <= 0 || height <= 0)
            throw new IllegalArgumentException("粒子区域必须为正: " + width + "x" + height);
        if (count <= 0)
            throw new IllegalArgumentException("粒子数必须为正: " + count);
        if (tints == null || tints.length == 0)
            throw new IllegalArgumentException("至少需要一个色调");
        this.width = width;
        this.height = height;
        this.motes = new ArrayList<>(count);
        this.coreShades = buildShadeTable(tints, MAX_ALPHA);
        this.haloShades = buildShadeTable(tints, MAX_ALPHA / 5);
        Random random = new Random(0x5EEDL);
        for (int i = 0; i < count; i++)
            motes.add(newMote(random, tints.length));
    }
    /** Function: 预生成「色调 × 亮度」的颜色表, 逐帧取用即可, 不再 new Color。 */
    private static Color[][] buildShadeTable(Color[] tints, int maxAlpha)
    {
        Color[][] table = new Color[tints.length][ALPHA_STEPS];
        for (int tint = 0; tint < tints.length; tint++)
        {
            Color base = tints[tint];
            for (int step = 0; step < ALPHA_STEPS; step++)
            {
                int alpha = Math.round(maxAlpha * (step + 1) / (float) ALPHA_STEPS);
                table[tint][step] = new Color(base.getRed(), base.getGreen(), base.getBlue(), alpha);
            }
        }
        return table;
    }
    /** Function: 生成一颗落在区域内的粒子, 速度以「向上缓慢漂移」为主。 */
    private static Mote newMote(Random random, int tintCount)
    {
        Mote mote = new Mote();
        mote.x = random.nextDouble() * 1.0;
        mote.y = random.nextDouble() * 1.0;
        mote.velocityX = (random.nextDouble() - 0.5) * 0.16;
        mote.velocityY = -(0.04 + random.nextDouble() * 0.14);
        mote.radius = 1.2 + random.nextDouble() * 2.0;
        mote.phase = random.nextDouble() * Math.PI * 2;
        mote.swayAmplitude = 0.08 + random.nextDouble() * 0.22;
        mote.tintIndex = random.nextInt(tintCount);
        return mote;
    }
    /**
     * Function: 每帧推进一步 —— 漂移、左右轻摆、越界回卷、亮度相位前进。
     * <p>坐标按 0..1 归一化保存, 绘制时才乘回区域尺寸, 这样区域尺寸变化不会让粒子跳位。
     */
    @Override
    protected void onFrame(int frameIndex)
    {
        for (int i = 0; i < motes.size(); i++)
        {
            Mote mote = motes.get(i);
            mote.phase += 0.018;
            mote.x += mote.velocityX / width + Math.sin(mote.phase) * mote.swayAmplitude / width;
            mote.y += mote.velocityY / height;
            if (mote.y < -0.02)
            {
                mote.y = 1.02;
                mote.x = (mote.x + 0.37) % 1.0;
            }
            if (mote.x < -0.02)
                mote.x += 1.04;
            else if (mote.x > 1.02)
                mote.x -= 1.04;
        }
    }
    /** Function: 画所有粒子 —— 外层柔光 + 内层亮心, 半径与亮度由相位驱动。 */
    @Override
    public void overlay(Graphics2D g)
    {
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (int i = 0; i < motes.size(); i++)
            {
                Mote mote = motes.get(i);
                double glow = 0.5 + 0.5 * Math.sin(mote.phase);
                int step = (int) Math.min(ALPHA_STEPS - 1, Math.round(glow * (ALPHA_STEPS - 1)));
                double centerX = mote.x * width;
                double centerY = mote.y * height;
                double haloRadius = mote.radius * 2.6;
                scratchShape.setFrame(centerX - haloRadius, centerY - haloRadius, haloRadius * 2, haloRadius * 2);
                layer.setColor(haloShades[mote.tintIndex][step]);
                layer.fill(scratchShape);
                scratchShape.setFrame(centerX - mote.radius, centerY - mote.radius, mote.radius * 2, mote.radius * 2);
                layer.setColor(coreShades[mote.tintIndex][step]);
                layer.fill(scratchShape);
            }
        }
        finally
        {
            layer.dispose();
        }
    }
}
