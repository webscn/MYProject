package framework.widget;

import framework.Element;
import framework.ThemePalette;

import java.awt.Graphics2D;
import java.awt.Shape;

public class ShapeElement implements Element
{
    int paintKey = 0;
    Shape shape; public Shape getShape(){return shape;}
    public ShapeElement(Shape shape, int paintKey)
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
            g2.setPaint(ThemePalette.getPaint(paintKey));
            g2.fill(shape);
        }
        finally
        {
            g2.dispose();
        }
    }
}
