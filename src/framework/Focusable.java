package framework;

import framework.widget.ButtonState;
public interface Focusable
{
    public void applyState(ButtonState state);
    public default void setFocused()
    {
        applyState(ButtonState.FOCUSED);
    }
    public default void setUnfocused()
    {
        applyState(ButtonState.NORMAL);
    }
}
