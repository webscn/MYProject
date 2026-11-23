// import java.util.function.Consumer;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
public class Element 
{
    int paintKey = 0; 
    Shape shape; public Shape getShape(){return shape;}
    public static final Element DEFAULT = new Element(new Rectangle.Double(0, 0, 100, 100), 0);
    public Element(Shape shape, int paintKey)
    {
        this.shape = shape;
        this.paintKey = paintKey;
    }

    public void paintSelf(Graphics2D g)
    {
        if (paintKey == -1)
            return;
        Graphics2D g2 = (Graphics2D) g.create();
        try 
        {
            g2.setPaint(Theme.getPaint(paintKey));
            g2.fill(shape);
        }
        finally 
        {
            g2.dispose();
        }
    }
}