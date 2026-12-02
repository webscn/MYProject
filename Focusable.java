public interface Focusable
{
    public void setState(ButtonState state);
    public default void setFocused()
    {
        setState(ButtonState.FOCUSED);
    }
    public default void setUnfocused()
    {
        setState(ButtonState.NORMAL);
    }
}
