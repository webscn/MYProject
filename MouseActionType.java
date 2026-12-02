public enum MouseActionType
{
    LPRESS(1),
    ENTER(2),
    LRELEASE(3),
    RPRESS(4),
    RRELEASE(5),
    EXIT(6),
    NONE(7),
    CLICK(8),
    SCROLL(9),
    DOUBLE_CLICK(10);
    private final int code;

    MouseActionType(int code)
    {
        this.code = code;
    }

    public int getCode()
    {
        return code;
    }
}
