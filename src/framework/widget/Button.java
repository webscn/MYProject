package framework.widget;

import framework.Clickable;
import framework.Element;
import framework.Focusable;
import framework.MouseAction;
import framework.Node;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Function: 带按压/悬停/选中三态外观的按钮。
 * <p>状态不直接存成 {@link ButtonState}，而是由 {@link ControlState} 的三个状态位
 * 推导，避免事件顺序把控件卡在错误外观上。
 */
public class Button extends Node implements Clickable, Focusable
{
    public Button()
    {
        super();
        addChild(subNode);
    }

    private List<Consumer<MouseAction>> reactions = new ArrayList<>();
    public List<Consumer<MouseAction>> getReactions()
    {
        return reactions;
    }

    @Override public void update()
    {
        rebuildStateElements();
        super.update();
    }

    protected final ControlState control = new ControlState();

    /** Function: 当前应该显示的视觉状态（派生值，不可直接设置）。 */
    public ButtonState getState()
    {
        return control.derive();
    }

    @Override
    public void setFocused(boolean focused)
    {
        if (control.setFocused(focused))
        {
            subDirty = true;
        }
    }

    protected Node subNode = new Node();
        protected void rebuildStateElements()
        {
            if(subDirty)
            {
                subNode.clearElements();
                subNode.addElement(subElements[getState().getCode()]);
                subDirty = false;
            }
        }
    protected Element[] subElements = new Element[ButtonState.values().length];
        public Button setStateElements(Element... elements)
        {
            subElements = elements;
            return this;
        }
    protected boolean subDirty = true;

    /** Function: 把指针事件翻译成状态位；状态派生结果变化时才重建元素。 */
    public void updateStateFor(MouseAction event)
    {
        if (control.applyMouseAction(event.action()))
        {
            subDirty = true;
        }
    }

}
