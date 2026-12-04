package framework.widget;
public enum ButtonState
{
    NORMAL(0),
    PRESSED(1),
    HOVERED(2),
    DISABLED(3),
    FOCUSED(4);
    private final int code;
    ButtonState(int code)
    {
        this.code = code;
    }
    public int getCode()
    {
        return code;
    }
}
