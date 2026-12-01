public enum MouseActionType
{
    LPRESS(1),
    ENTER(2),
    LRELEASE(3),
    RPRESS(4),
    RRELEASE(5),
    EXIT(6),
    NONE(7),
    CLICK(8); // 抬手确认: 由 Router 在"按下未中断"的 LRELEASE 之后补发, 业务动作只认它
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