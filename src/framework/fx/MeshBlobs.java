package framework.fx;
import framework.OverlayAnimation;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.geom.Point2D;
import java.awt.Rectangle;
public final class MeshBlobs extends OverlayAnimation
{
    private static final float[] STOPS = {0f, 0.55f, 1f};
    private final Blob[] blobs;
    private int cachedWidth = -1;
    private int cachedHeight = -1;
    public MeshBlobs()
    {
        this(new Blob[]
        {
            new Blob(0.18, 0.12, 0.42, new Color(0x29, 0x97, 0xFF), 138, 0.0),
            new Blob(0.82, 0.40, 0.38, new Color(0xBF, 0x5A, 0xF2), 130, -0.16),
            new Blob(0.42, 0.92, 0.34, new Color(0xFF, 0x37, 0x5F), 104, -0.31),
            new Blob(0.24, 0.62, 0.30, new Color(0xFF, 0x9F, 0x0A), 78, -0.47),
            new Blob(0.78, 0.84, 0.28, new Color(0x30, 0xD1, 0x58), 66, -0.62)
        });
    }
    public MeshBlobs(Blob[] blobs)
    {
        if (blobs == null || blobs.length == 0) throw new IllegalArgumentException("柔光团不能为空");
        this.blobs = blobs;
    }
    @Override
    protected void onFrame(int frameIndex)
    {
    }
    @Override
    public void overlay(Graphics2D g)
    {
        Rectangle clip = g.getClipBounds();
        int w = clip != null && clip.width > 0 ? clip.width : 830;
        int h = clip != null && clip.height > 0 ? clip.height : 700;
        if (w != cachedWidth || h != cachedHeight)
        {
            cachedWidth = w;
            cachedHeight = h;
        }
        double frame = getFrameIndex();
        for (Blob blob : blobs)
        {
            double phase = frame * 0.006 + blob.offset;
            double cx = (blob.x + Math.cos(phase) * 0.06) * w;
            double cy = (blob.y + Math.sin(phase * 1.3) * 0.05) * h;
            double radius = Math.max(blob.radius * w, 40) * (0.92 + Math.sin(phase * 0.8) * 0.10);
            RadialGradientPaint paint = new RadialGradientPaint(
                    new Point2D.Double(cx, cy), (float) radius, STOPS,
                    new Color[]
                    {
                        withAlpha(blob.color, blob.alpha),
                        withAlpha(blob.color, (int) (blob.alpha * 0.42)),
                        withAlpha(blob.color, 0)
                    },
                    MultipleGradientPaint.CycleMethod.NO_CYCLE);
            g.setPaint(paint);
            g.fillRect(0, 0, w, h);
        }
        g.setPaint(null);
    }

    private static Color withAlpha(Color color, int alpha)
    {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.max(0, Math.min(255, alpha)));
    }

    /** Function: 一团柔光 —— 归一化位置/半径 + 颜色 + 中心 alpha + 相位偏移(用于错开漂移节奏)。 */
    public static final class Blob
    {
        private final double x;
        private final double y;
        private final double radius;
        private final Color color;
        private final int alpha;
        private final double offset;

        public Blob(double x, double y, double radius, Color color, int alpha, double offset)
        {
            this.x = x;
            this.y = y;
            this.radius = radius;
            this.color = color;
            this.alpha = alpha;
            this.offset = offset;
        }
    }
}
