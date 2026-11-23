import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
public class TextElement extends Element
{
    public TextElement(Rectangle2D rect, int paintKey, String text)
    {
        super(rect, paintKey);
        this.text = text;
    }
    //--------------------------------text--------------------------------
    private final String text;  public String   getText(){return text;}
    //--------------------------------paint--------------------------------
    @Override public void paintSelf(Graphics2D g)
    {
        // super.paintSelf(g);                    // 先填矩形底色(基类自带 create/dispose, 不污染 g)
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            g2.setFont(Theme.getFont(paintKey));
            g2.setPaint(Theme.getPaint(paintKey));
            FontMetrics fm = g2.getFontMetrics();
            Rectangle2D box = getShape().getBounds2D();
            double x = box.getCenterX() - fm.stringWidth(text) / 2.0;
            double y = box.getCenterY() + (fm.getAscent() - fm.getDescent()) / 2.0;
            g2.drawString(text, Math.round(x), Math.round(y));
        }
        finally
        {
            g2.dispose();
        }
    }

}
