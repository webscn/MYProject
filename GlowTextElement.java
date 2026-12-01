import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
public class GlowTextElement implements Element
{
    private static final int ROUNDS = 24; // 模糊轮数: σ=√(2×ROUNDS)≈7px, 想晕更远加大 (pad 要跟着 ≥3σ)
    private final String text;
    private final Font font;
    private final Color coreColor; // 文字本体色
    private final Color glowColor; // 光晕色(比本体淡+偏冷才像发光)
    private double glowAlpha = 1; // 光晕层透明度, 呼吸动画写这里
    public void setGlowAlpha(double alpha)
    {
        glowAlpha = Math.max(0, Math.min(1, alpha));
    }
    private BufferedImage glowSprite = null; // 预计算光晕贴图: 只糊一次, 每帧只 drawImage
    public GlowTextElement(String text, Font font, Color coreColor, Color glowColor)
    {
        this.text = text;
        this.font = font;
        this.coreColor = coreColor;
        this.glowColor = glowColor;
    }
    //--------------------------------paint--------------------------------
    public void paintSelf(Graphics2D g)
    {
        if (glowSprite == null) // 懒构建: 首帧才有 FontMetrics 可量宽
        {
            glowSprite = buildGlow(g);
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) glowAlpha));
            g2.drawImage(glowSprite, -glowSprite.getWidth() / 2, -glowSprite.getHeight() / 2, null); // 光晕以锚点为中心
            g2.setComposite(AlphaComposite.SrcOver); // 本体不参与呼吸, 恢复正常合成
            g2.setFont(font);
            g2.setColor(coreColor);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, Math.round(-fm.stringWidth(text) / 2.0), Math.round((fm.getAscent() - fm.getDescent()) / 2.0)); // 文字几何中心=锚点(0,0)
        }
        finally
        {
            g2.dispose();
        }
    }
    /** Function: 白字→横纵各两次一维高斯卷积→SrcIn 染成光晕色, 初始化算一次
     *  <p>Caller: paintSelf 首帧 */
    private BufferedImage buildGlow(Graphics2D g)
    {
        FontMetrics fm = g.getFontMetrics(font);
        int tw = fm.stringWidth(text), th = fm.getHeight();
        int pad = 24; // 光晕外扩余量: 想晕得更远改这里 (≈3σ)
        int w = tw + pad * 2, h = th + pad * 2;
        BufferedImage mask = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); // 白形即"亮部"
        Graphics2D mg = mask.createGraphics();
        mg.setFont(font);
        mg.setColor(Color.WHITE);
        mg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        mg.drawString(text, pad, pad + fm.getAscent()); // 文字块竖直居中: 中心=pad+th/2=h/2
        mg.dispose();
        float[] gauss = {1 / 16f, 4 / 16f, 6 / 16f, 4 / 16f, 1 / 16f}; // 一维高斯: 横纵各两次≈9px 晕
        ConvolveOp hOp = new ConvolveOp(new Kernel(5, 1, gauss), ConvolveOp.EDGE_NO_OP, null);
        ConvolveOp vOp = new ConvolveOp(new Kernel(1, 5, gauss), ConvolveOp.EDGE_NO_OP, null);
        BufferedImage pass1 = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        BufferedImage pass2 = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        hOp.filter(mask, pass1);
        for (int i = 0; i < ROUNDS; i++) // 轮数控制晕的范围: σ=√(2×ROUNDS)≈7px, 与 GlowShapeElement 同款
        {
            vOp.filter(pass1, pass2);
            hOp.filter(pass2, pass1);
        } // 卷积不能原地 filter, 两张缓冲交替
        BufferedImage tinted = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D tg = tinted.createGraphics();
        tg.drawImage(pass1, 0, 0, null);
        tg.setComposite(AlphaComposite.SrcIn); // 保 alpha 换色: 白形染成光晕色
        tg.setColor(glowColor);
        tg.fillRect(0, 0, w, h);
        tg.dispose();
        return tinted;
    }
}
