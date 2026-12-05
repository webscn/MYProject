package framework.widget;

import framework.MouseActionType;

/**
 * Function: 控件的交互状态位。
 * <p>悬停、按压、选中是三个彼此独立的事实：前两个由指针事件写入，选中由焦点系统
 * 写入。视觉状态 {@link ButtonState} 只是它们的派生结果，不作为唯一事实存储。
 * <p>这样事件顺序不再影响最终外观：按下后拖出控件、焦点被外力清掉、事件重复或
 * 丢失，都不会留下"卡在某个状态"的控件。
 */
public final class ControlState
{
    private boolean hovered;
    private boolean pressed;
    private boolean focused;

    public boolean isHovered() { return hovered; }

    public boolean isPressed() { return pressed; }

    public boolean isFocused() { return focused; }

    /**
     * Function: 写入悬停位。
     * @return 状态位是否真的发生变化
     */
    public boolean setHovered(boolean hovered)
    {
        if (this.hovered == hovered)
        {
            return false;
        }
        this.hovered = hovered;
        return true;
    }

    /**
     * Function: 写入按压位。
     * @return 状态位是否真的发生变化
     */
    public boolean setPressed(boolean pressed)
    {
        if (this.pressed == pressed)
        {
            return false;
        }
        this.pressed = pressed;
        return true;
    }

    /**
     * Function: 写入选中位。
     * @return 状态位是否真的发生变化
     */
    public boolean setFocused(boolean focused)
    {
        if (this.focused == focused)
        {
            return false;
        }
        this.focused = focused;
        return true;
    }

    /**
     * Function: 由三个状态位推导应该显示的视觉状态（按压 &gt; 选中 &gt; 悬停 &gt; 正常）。
     */
    public ButtonState derive()
    {
        if (pressed)
        {
            return ButtonState.PRESSED;
        }
        if (focused)
        {
            return ButtonState.FOCUSED;
        }
        if (hovered)
        {
            return ButtonState.HOVERED;
        }
        return ButtonState.NORMAL;
    }

    /**
     * Function: 把一次指针事件翻译成状态位。
     * <p>关键约定：{@code LEFT_RELEASE} 只清按压位，不假设指针还在控件上；
     * 悬停位只由 {@code ENTER}/{@code EXIT} 维护。于是"按下后拖出控件再松开"
     * 必然回到 NORMAL，而不是停在 HOVERED。
     * @param type 事件类型
     * @return 派生状态是否发生变化
     */
    public boolean applyMouseAction(MouseActionType type)
    {
        ButtonState previous = derive();
        switch (type)
        {
            case LEFT_PRESS:
                setHovered(true);
                setPressed(true);
                break;
            case LEFT_RELEASE:
                setPressed(false);
                break;
            case ENTER:
                setHovered(true);
                break;
            case EXIT:
                /* 指针已经离开: 悬停与按压一起清掉, 按压被取消(不再产生 CLICK)。 */
                setHovered(false);
                setPressed(false);
                break;
            default:
                break;
        }
        return previous != derive();
    }
}
