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
    //--------------------------------😊implements--------------------------------
    private List<Consumer<MouseAction>> reactions = new ArrayList<>();
    public void applyReaction(MouseAction event)
    {
        changeState(event);
        for (Consumer<MouseAction> reaction : reactions) 
        {
            reaction.accept(event);
        }
    }
    public void addReacton(Consumer<MouseAction> reaction)
    {
        reactions.add(reaction);
    }
    //--------------------------------update--------------------------------

    @Override public void update()
    {
        updateSubNode();
        super.update();
    }
    //---------------------------------state--------------------------------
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
    protected Element[] subElements = new Element[10];
        public Button setSubElement(Element... elements)
        {
            subElements = elements;
            return this;
        }
    protected boolean subDirty = true;
    protected void changeState(MouseAction event)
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
            default:
                setState(ButtonState.NORMAL);
                break;
        }
        if(Laststate != state)
        {
            subDirty = true;
        }
        return;
    }

}