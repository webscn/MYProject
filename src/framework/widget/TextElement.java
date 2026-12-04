package framework.widget;

import framework.Element;
import framework.ThemePalette;

import java.awt.FontMetrics;
import java.awt.Graphics2D;
public class TextElement implements Element
{
    private final TextLayout layout; public TextLayout getLayout(){return layout;}
    private final int paintKey;
    public TextElement(TextLayout layout, int paintKey)
    {
        this.layout = layout;
        this.paintKey = paintKey;
    }

    public void paintSelf(Graphics2D g)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            g2.setFont(ThemePalette.getFont(paintKey));
            g2.setPaint(ThemePalette.getPaint(paintKey));
            FontMetrics fm = g2.getFontMetrics();
            int x = (int) Math.round(layout.leftAlign()
                ? layout.position().x()
                : layout.position().x() - fm.stringWidth(layout.text()) / 2.0);
            int y = (int) Math.round(layout.position().y() + (fm.getAscent() - fm.getDescent()) / 2.0);
            g2.drawString(layout.text(), x, y);
        }
        finally
        {
            g2.dispose();
        }
    }
}
