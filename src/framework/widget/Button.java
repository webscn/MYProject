package framework.widget;

import framework.Clickable;
import framework.MouseAction;
import framework.MouseActionType;
import framework.Node;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
public class Button extends Node implements Clickable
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

    protected ButtonState state = ButtonState.NORMAL; public ButtonState getState() { return state; }
        public void applyState(ButtonState newState)
        {
            if (state == newState)
            {
                return;
            }
            state = newState;
            subDirty = true;
        }
    protected Node subNode = new Node();
        protected void rebuildStateElements()
        {
            if(subDirty)
            {
                subNode.clearElements();
                subNode.addElement(subElements[state.getCode()]);
                subDirty = false;
            }
        }
    protected ShapeElement[] subElements = new ShapeElement[10];
        public Button setStateElements(ShapeElement... elements)
        {
            subElements = elements;
            return this;
        }
    protected boolean subDirty = true;
    public void updateStateFor(MouseAction event)
    {
        ButtonState Laststate = state;
        switch (event.action())
        {
            case MouseActionType.LEFT_PRESS:
                applyState(ButtonState.PRESSED);
                break;
            case MouseActionType.ENTER:
                applyState(ButtonState.HOVERED);
                break;
            case MouseActionType.LEFT_RELEASE:
                applyState(ButtonState.HOVERED);
                break;
            case MouseActionType.EXIT:
                applyState(ButtonState.NORMAL);
                break;
            case MouseActionType.CLICK:
                break;
            case MouseActionType.NONE:
                break;
            default:
                break;
        }
        if(Laststate != state)
        {
            subDirty = true;
        }
        return;
    }

}
