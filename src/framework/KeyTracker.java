package framework;

import java.awt.event.*;
import javax.swing.*;
public class KeyTracker extends KeyAdapter
{
    private static KeyTracker keyTracker = null;
    private KeyTracker(JComponent jComponent)
    {
        jComponent.addKeyListener(this);
    }
    public static KeyTracker installOn(JComponent jComponent)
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
    @Override public void keyTyped(KeyEvent key)
    {

        InputRouter.getInstance().routeKeyAction(key.getKeyChar());
    }

}
