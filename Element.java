// import java.util.function.Consumer;
import java.awt.Graphics2D;
import java.awt.Shape;
public class Element 
{
    int paintKey = 0; 
    Shape shape; public Shape getShape(){return shape;}
    
    public Element(Shape shape, int paintKey)
    {
        this.shape = shape;
        this.paintKey = paintKey;
    }

    public void paintSelf(Graphics2D g)
    {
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