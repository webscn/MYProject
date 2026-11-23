import javax.swing.*;
import java.awt.event.*;
public class KeyTracker extends KeyAdapter
{
    Router router = Router.getInstance();
    private static KeyTracker keyTracker = null;
    private KeyTracker(JComponent jComponent)
    {
        jComponent.addKeyListener(this);
    }
    public static KeyTracker initialKeyTracker(JComponent jComponent)
    {
        if (keyTracker != null)
        {
            return keyTracker;
        }
        keyTracker = new KeyTracker(jComponent);
        return keyTracker;
    }
    public static KeyTracker getInstance()
    {
        if (keyTracker == null)
        {
            return null;
        }
        return keyTracker;
    }
    @Override public void keyPressed(KeyEvent key)
    {
        
        router.routeKeyAction(key.getKeyChar());
    }
    
}
