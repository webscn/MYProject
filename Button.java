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
    //--------------------------------paint--------------------------------
    public Button setSubElement(Element... element)
    {
        subElements = element;
        return this;
    }
    @Override public void update()
    {
        if(subDirty)
        {
            subNode.clearElement();
            subNode.addElement(subElements[state.getCode()]);
            subDirty = false;
        }
        super.update();
    }
    private ButtonState state = ButtonState.NORMAL;
    private Node subNode = new Node();
    private Element[] subElements = new Element[10];
    private boolean subDirty = true;
    private void changeState(MouseAction event)
    {
        ButtonState stateCopy = state;
        switch (event.action())
        {
            case MouseActionType.LPRESS:
                state = ButtonState.PRESSED;
                break;
            case MouseActionType.ENTER:
                state = ButtonState.HOVERED;
                break;
            case MouseActionType.LRELEASE:
                state = ButtonState.HOVERED;
                break;
            case MouseActionType.EXIT:
                state = ButtonState.NORMAL;
                break;
            default:
                state = ButtonState.NORMAL;
                break;
        }
        if(stateCopy != state)
        {
            subDirty = true;
        }
        return;
    }

}