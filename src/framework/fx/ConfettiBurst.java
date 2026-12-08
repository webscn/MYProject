package framework.fx;

import framework.EasingCurve;
import framework.OverlayAnimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.Random;

/**
 * Function: 终局礼花 —— 从上方洒下并翻滚飘落的多色纸片, 一次性播放。
 * 每片纸有独立的水平漂移、旋转与寿命, 颜色表预建; 用 AffineTransform 让纸片边落边翻。
 * 是 OverlayAnimation, 挂在一个覆盖全屏的透明 host 上, 不参与命中。
 * Caller: GameScene.endGame 终局时挂到全屏 host。
 */
public final class ConfettiBurst extends OverlayAnimation
{
    private static final int DURATION = 150;
    private static final int PIECES = 90;
    private static final int ALPHA_STEPS = 16;
    private final int width;
    private final int height;
    private final float[] xs, ys, drifts, falls, angles, spins;
    private final int[] colorIndexes;
    private final Color[][] shades;
    private final Rectangle2D.Double piece = new Rectangle2D.Double();
    private final AffineTransform transform = new AffineTransform();

    public ConfettiBurst(int width, int height, Color[] palette)
    {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("礼花区域必须为正");
        if (palette == null || palette.length == 0) throw new IllegalArgumentException("礼花色调不能为空");
        this.width = width;
        this.height = height;
        Random random = new Random(0xC0FFEEL);
        xs = new float[PIECES];
        ys = new float[PIECES];
        drifts = new float[PIECES];
        falls = new float[PIECES];
        angles = new float[PIECES];
        spins = new float[PIECES];
        colorIndexes = new int[PIECES];
        for (int i = 0; i < PIECES; i++)
        {
            xs[i] = random.nextFloat() * width;
            ys[i] = -random.nextFloat() * height * 0.5f;
            drifts[i] = (random.nextFloat() - 0.5f) * 1.6f;
            falls[i] = 2.5f + random.nextFloat() * 3.5f;
            angles[i] = random.nextFloat() * (float) Math.PI * 2;
            spins[i] = (random.nextFloat() - 0.5f) * 0.22f;
            colorIndexes[i] = random.nextInt(palette.length);
        }
        shades = new Color[palette.length][ALPHA_STEPS];
        for (int c = 0; c < palette.length; c++)
        {
            for (int s = 0; s < ALPHA_STEPS; s++)
            {
                int alpha = Math.round(230 * (s + 1) / (float) ALPHA_STEPS);
                shades[c][s] = new Color(palette[c].getRed(), palette[c].getGreen(), palette[c].getBlue(), alpha);
            }
        }
        setEndByFrame(DURATION);
    }

    @Override
    protected void onFrame(int frameIndex)
    {
    }

    @Override
    public void overlay(Graphics2D g)
    {
        double progress = Math.min(1.0, getFrameIndex() / (double) DURATION);
        Graphics2D layer = (Graphics2D) g.create();
        try
        {
            layer.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (int i = 0; i < PIECES; i++)
            {
                float x = (float) (xs[i] + drifts[i] * getFrameIndex());
                float y = (float) (ys[i] + falls[i] * getFrameIndex());
                if (y > height) continue;
                float angle = (float) (angles[i] + spins[i] * getFrameIndex());
                int step = Math.min(ALPHA_STEPS - 1, (int) Math.round((1 - progress * 0.6) * (ALPHA_STEPS - 1)));
                layer.setColor(shades[colorIndexes[i]][step]);
                piece.setFrame(x - 5, y - 8, 10, 16);
                transform.setToRotation(angle, x, y);
                java.awt.Shape spun = transform.createTransformedShape(piece);
                layer.fill(spun);
            }
        }
        finally
        {
            layer.dispose();
        }
    }
}
