import java.util.List;
import java.util.function.Consumer;
import java.util.ArrayList;
public class Button extends Node implements Clickable
{
        public Button()
        {
            super();
            addChildren(subNode);
        }

    private List<Consumer<MouseAction>> reactions = new ArrayList<>();
    public List<Consumer<MouseAction>> getReactions()
    {
        return reactions;
    }

    @Override public void update()
    {
        updateSubNode();
        super.update();
    }

    protected ButtonState state = ButtonState.NORMAL; public ButtonState getState() { return state; }
        public void setState(ButtonState newState)
        {
            if (state == newState)
            {
                return;
            }
            state = newState;
            subDirty = true;
        }
    protected Node subNode = new Node();
        protected void updateSubNode()
        {
            if(subDirty)
            {
                subNode.clearElement();
                subNode.addElement(subElements[state.getCode()]);
                subDirty = false;
            }
        }
    protected ShapeElement[] subElements = new ShapeElement[10];
        public Button setSubElement(ShapeElement... elements)
        {
            subElements = elements;
            return this;
        }
    protected boolean subDirty = true;
    public void changeState(MouseAction event)
    {
        ButtonState Laststate = state;
        switch (event.action())
        {
            case MouseActionType.LPRESS:
                setState(ButtonState.PRESSED);
                break;
            case MouseActionType.ENTER:
                setState(ButtonState.HOVERED);
                break;
            case MouseActionType.LRELEASE:
                setState(ButtonState.HOVERED);
                break;
            case MouseActionType.EXIT:
                setState(ButtonState.NORMAL);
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
