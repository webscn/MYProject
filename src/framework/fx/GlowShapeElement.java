package framework.fx;

import framework.Element;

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
    private static final int PAD = 24;
    private static final int ROUNDS = 24;
    private final Shape shape;
    private final Color glowColor;
    private double glowAlpha = 1;
    public void setGlowAlpha(double alpha)
    {
        glowAlpha = Math.max(0, Math.min(1, alpha));
    }
    private BufferedImage glowSprite = null;
    public GlowShapeElement(Shape shape, Color glowColor)
    {
        this.shape = shape;
        this.glowColor = glowColor;
    }

    public void paintSelf(Graphics2D g)
    {
        if (glowSprite == null)
        {
            glowSprite = buildGlow();
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            Rectangle2D b = shape.getBounds2D();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) glowAlpha));
            g2.drawImage(glowSprite, (int) b.getX() - PAD, (int) b.getY() - PAD, null);
        }
        finally
        {
            g2.dispose();
        }
    }

    private BufferedImage buildGlow()
    {
        Rectangle2D b = shape.getBounds2D();
        int w = (int) Math.ceil(b.getWidth()) + PAD * 2, h = (int) Math.ceil(b.getHeight()) + PAD * 2;
        BufferedImage mask = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D mg = mask.createGraphics();
        mg.translate(PAD - b.getX(), PAD - b.getY());
        mg.setColor(Color.WHITE);
        mg.fill(shape);
        mg.dispose();
        float[] gauss = {1 / 16f, 4 / 16f, 6 / 16f, 4 / 16f, 1 / 16f};
        ConvolveOp hOp = new ConvolveOp(new Kernel(5, 1, gauss), ConvolveOp.EDGE_NO_OP, null);
        ConvolveOp vOp = new ConvolveOp(new Kernel(1, 5, gauss), ConvolveOp.EDGE_NO_OP, null);
        BufferedImage p1 = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        BufferedImage p2 = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        hOp.filter(mask, p1);
        for (int i = 0; i < ROUNDS; i++)
        {
            vOp.filter(p1, p2);
            hOp.filter(p2, p1);
        }
        BufferedImage tinted = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D tg = tinted.createGraphics();
        tg.drawImage(p1, 0, 0, null);
        tg.setComposite(AlphaComposite.SrcIn);
        tg.setColor(glowColor);
        tg.fillRect(0, 0, w, h);
        tg.dispose();
        return tinted;
    }
}
