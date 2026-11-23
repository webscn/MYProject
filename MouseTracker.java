import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JComponent;
public class MouseTracker extends MouseAdapter
{
    private MouseRouter mouseRouter = MouseRouter.getInstance();
    private static MouseTracker mouseTracker = null;
    private MouseTracker(JComponent canvas)
    {
        canvas.addMouseListener(this);
        canvas.addMouseMotionListener(this);
    }
    public static MouseTracker initialMouseTracker(JComponent canvas)
    {
        if (mouseTracker != null)
        {
            return mouseTracker;
        }
        mouseTracker = new MouseTracker(canvas);
        return mouseTracker;
    }
    //--------------------------------MouseListener--------------------------------
    @Override
    public void mousePressed(MouseEvent e)
    {
        if (e.getButton() == MouseEvent.BUTTON1)
        {
            updatePosition(e, MouseActionType.LPRESS);
        }
        else if (e.getButton() == MouseEvent.BUTTON3)
        {
            updatePosition(e, MouseActionType.RPRESS);
        }
    }
    @Override
    public void mouseReleased(MouseEvent e)
    {
        if (e.getButton() == MouseEvent.BUTTON1)
        {
            updatePosition(e, MouseActionType.LRELEASE);
        }
        else if (e.getButton() == MouseEvent.BUTTON3)
        {
            updatePosition(e, MouseActionType.RRELEASE);
        }
    }
    @Override
    public void mouseMoved(MouseEvent e)
    {
        updatePosition(e, MouseActionType.NONE);
    }
    //--------------------------------update--------------------------------
    private void updatePosition(MouseEvent e, MouseActionType type)
    {
        mouseRouter.RouteMouseAction(new MouseAction(type, new Pair(e.getX(), e.getY())));
    }
}