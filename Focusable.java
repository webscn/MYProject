public interface Focusable
{
    public void setState(ButtonState state); // default 焦点实现走状态色, 实现方须能置状态
    public default void setFocused()
    {
        setState(ButtonState.FOCUSED);
    }
    public default void setUnfocused()
    {
        setState(ButtonState.NORMAL);
    }
}
