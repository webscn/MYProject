import java.awt.FontMetrics;
import java.awt.Graphics2D;
public class TextElement implements Element
{
    private final TextShape shape; public TextShape getShape(){return shape;}
    private final int paintKey;
    public TextElement(TextShape shape, int paintKey)
    {
        this.shape = shape;
        this.paintKey = paintKey;
    }

    public void paintSelf(Graphics2D g)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            g2.setFont(Theme.getFont(paintKey));
            g2.setPaint(Theme.getPaint(paintKey));
            FontMetrics fm = g2.getFontMetrics();
            int x = (int) Math.round(shape.leftAlign()
                ? shape.position().x()
                : shape.position().x() - fm.stringWidth(shape.text()) / 2.0);
            int y = (int) Math.round(shape.position().y() + (fm.getAscent() - fm.getDescent()) / 2.0);
            g2.drawString(shape.text(), x, y);
        }
        finally
        {
            g2.dispose();
        }
    }
}
