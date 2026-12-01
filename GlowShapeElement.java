import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
public class GlowShapeElement implements Element
{
    private static final int PAD = 24; // 光晕外扩余量: 想晕得更远改这里 (≈3σ)
    private static final int ROUNDS = 24; // 模糊轮数: σ=√(2×ROUNDS)≈7px, 想晕更远加大 (PAD 要跟着 ≥3σ)
    private final Shape shape;
    private final Color glowColor; // 光晕色(比本体淡+偏冷才像发光)
    private double glowAlpha = 1; // 光晕层透明度, 呼吸/hover 动画写这里
    public void setGlowAlpha(double alpha)
    {
        glowAlpha = Math.max(0, Math.min(1, alpha));
    }
    private BufferedImage glowSprite = null; // 预计算光晕贴图: 只糊一次, 每帧只 drawImage
    public GlowShapeElement(Shape shape, Color glowColor)
    {
        this.shape = shape;
        this.glowColor = glowColor;
    }
    //--------------------------------paint--------------------------------
    public void paintSelf(Graphics2D g)
    {
        if (glowSprite == null) // 懒构建: 首帧才量边界
        {
            glowSprite = buildGlow();
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            Rectangle2D b = shape.getBounds2D();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) glowAlpha));
            g2.drawImage(glowSprite, (int) b.getX() - PAD, (int) b.getY() - PAD, null); // 光晕对齐形状外扩 PAD
        }
        finally
        {
            g2.dispose();
        }
    }
    /** Function: 形状剪影→5-tap 高斯糊 2 轮(与 GlowTextElement 同款)→SrcIn 染成光晕色, 初始化算一次
     *  <p>Caller: paintSelf 首帧 */
    private BufferedImage buildGlow()
    {
        Rectangle2D b = shape.getBounds2D();
        int w = (int) Math.ceil(b.getWidth()) + PAD * 2, h = (int) Math.ceil(b.getHeight()) + PAD * 2;
        BufferedImage mask = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); // 白形即"亮部"
        Graphics2D mg = mask.createGraphics();
        mg.translate(PAD - b.getX(), PAD - b.getY()); // 剪影摆进贴图中央
        mg.setColor(Color.WHITE);
        mg.fill(shape);
        mg.dispose();
        float[] gauss = {1 / 16f, 4 / 16f, 6 / 16f, 4 / 16f, 1 / 16f}; // 一维高斯
        ConvolveOp hOp = new ConvolveOp(new Kernel(5, 1, gauss), ConvolveOp.EDGE_NO_OP, null);
        ConvolveOp vOp = new ConvolveOp(new Kernel(1, 5, gauss), ConvolveOp.EDGE_NO_OP, null);
        BufferedImage p1 = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); // 卷积不能原地 filter, 两张缓冲交替
        BufferedImage p2 = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        hOp.filter(mask, p1);
        for (int i = 0; i < ROUNDS; i++) // 轮数控制晕的范围: σ=√(2×ROUNDS)≈7px, 与 GlowTextElement 同款
        {
            vOp.filter(p1, p2);
            hOp.filter(p2, p1);
        }
        BufferedImage tinted = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D tg = tinted.createGraphics();
        tg.drawImage(p1, 0, 0, null);
        tg.setComposite(AlphaComposite.SrcIn); // 保 alpha 换色: 白形染成光晕色
        tg.setColor(glowColor);
        tg.fillRect(0, 0, w, h);
        tg.dispose();
        return tinted;
    }
}
