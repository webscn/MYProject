package framework;

/**
 * Function: 可持有键盘/选中焦点的控件。
 * <p>焦点是"选中"这一事实的唯一来源，由 {@link InputRouter#setFocused(Focusable)}
 * 统一写入；控件内部据此推导自己的视觉状态，不需要自己判断何时该清。
 */
public interface Focusable
{
    /**
     * Function: 设置是否持有焦点。
     * @param focused true 表示成为焦点，false 表示失焦
     */
    public void setFocused(boolean focused);

    /** Function: 成为焦点。 */
    public default void setFocused()
    {
        setFocused(true);
    }

    /** Function: 失焦。 */
    public default void setUnfocused()
    {
        setFocused(false);
    }
}
