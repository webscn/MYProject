package framework;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import javax.swing.JComponent;
public class MouseTracker extends MouseAdapter
{
    private static MouseTracker mouseTracker = null;
    private MouseTracker(JComponent canvas)
    {
        canvas.addMouseListener(this);
        canvas.addMouseMotionListener(this);
        canvas.addMouseWheelListener(this::updateScroll);
    }
    public static MouseTracker installOn(JComponent canvas)
    {
        if (mouseTracker != null)
        {
            return mouseTracker;
        }
        mouseTracker = new MouseTracker(canvas);
        return mouseTracker;
    }
    public static MouseTracker getInstance()
    {
        if (mouseTracker == null)
        {
            return null;
        }
        return mouseTracker;
    }

    @Override
    public void mousePressed(MouseEvent e)
    {
        if (e.getButton() == MouseEvent.BUTTON1)
        {
            updatePosition(e, MouseActionType.LEFT_PRESS);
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
            updatePosition(e, MouseActionType.LEFT_RELEASE);
        }
        else if (e.getButton() == MouseEvent.BUTTON3)
        {
            updatePosition(e, MouseActionType.RRELEASE);
        }
    }
    @Override
    public void mouseDragged(MouseEvent e)
    {
        updatePosition(e, MouseActionType.NONE);
    }
    @Override
    public void mouseMoved(MouseEvent e)
    {
        updatePosition(e, MouseActionType.NONE);
    }
    @Override
    public void mouseExited(MouseEvent e)
    {
        /* 指针离开组件后不再产生移动事件, 悬停与按压账本必须在这里一次性归还,
         * 否则按钮会停在悬停态、"按下未松"的控件会一直保持按压外观。 */
        InputRouter.getInstance().clearHover();
    }

    private void updatePosition(MouseEvent e, MouseActionType type)
    {
        InputRouter.getInstance().routeMouseAction(new MouseAction(type, new Vec2(e.getX(), e.getY())));
    }

    private void updateScroll(MouseWheelEvent e)
    {
        InputRouter.getInstance().routeMouseAction(new MouseAction(MouseActionType.SCROLL, new Vec2(e.getX(), e.getY()), e.getWheelRotation()));
    }
}
