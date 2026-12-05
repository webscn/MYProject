package framework.fx;

import framework.Element;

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
    private static final int ROUNDS = 24;
    private final String text;
    private final Font font;
    private final Color coreColor;
    private final Color glowColor;
    private double glowAlpha = 1;
    public void setGlowAlpha(double alpha)
    {
        glowAlpha = Math.max(0, Math.min(1, alpha));
    }
    private BufferedImage glowSprite = null;
    public GlowTextElement(String text, Font font, Color coreColor, Color glowColor)
    {
        this.text = text;
        this.font = font;
        this.coreColor = coreColor;
        this.glowColor = glowColor;
    }

    public void paintSelf(Graphics2D g)
    {
        if (glowSprite == null)
        {
            glowSprite = buildGlow(g);
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) glowAlpha));
            g2.drawImage(glowSprite, -glowSprite.getWidth() / 2, -glowSprite.getHeight() / 2, null);
            g2.setComposite(AlphaComposite.SrcOver);
            g2.setFont(font);
            g2.setColor(coreColor);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, Math.round(-fm.stringWidth(text) / 2.0), Math.round((fm.getAscent() - fm.getDescent()) / 2.0));
        }
        finally
        {
            g2.dispose();
        }
    }

    private BufferedImage buildGlow(Graphics2D g)
    {
        FontMetrics fm = g.getFontMetrics(font);
        int tw = fm.stringWidth(text), th = fm.getHeight();
        int pad = 24;
        int w = tw + pad * 2, h = th + pad * 2;
        BufferedImage mask = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D mg = mask.createGraphics();
        mg.setFont(font);
        mg.setColor(Color.WHITE);
        mg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        mg.drawString(text, pad, pad + fm.getAscent());
        mg.dispose();
        float[] gauss = {1 / 16f, 4 / 16f, 6 / 16f, 4 / 16f, 1 / 16f};
        ConvolveOp hOp = new ConvolveOp(new Kernel(5, 1, gauss), ConvolveOp.EDGE_NO_OP, null);
        ConvolveOp vOp = new ConvolveOp(new Kernel(1, 5, gauss), ConvolveOp.EDGE_NO_OP, null);
        BufferedImage pass1 = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        BufferedImage pass2 = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        hOp.filter(mask, pass1);
        for (int i = 0; i < ROUNDS; i++)
        {
            vOp.filter(pass1, pass2);
            hOp.filter(pass2, pass1);
        }
        BufferedImage tinted = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D tg = tinted.createGraphics();
        tg.drawImage(pass1, 0, 0, null);
        tg.setComposite(AlphaComposite.SrcIn);
        tg.setColor(glowColor);
        tg.fillRect(0, 0, w, h);
        tg.dispose();
        return tinted;
    }
}
