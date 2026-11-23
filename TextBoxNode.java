import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
public final class TextBoxNode extends Button implements Inputable
{
    public TextBoxNode()
    {
    }

    //--------------------------------implements EventListener--------------------------------
    List<Consumer<Character>> enterReaction = new ArrayList<>();
        public void addKeyReaction(Consumer<Character> key)
        {
            enterReaction.add(key);
        }
        public void applyKeyAction(Character key)
        {
            for (Consumer<Character> reaction : enterReaction)
            {
                reaction.accept(key);
            }
        }
        public void attachToRouter()
        {
            Router.setKeyBoardListener(this);
            setState(ButtonState.FOCUSED);
        }
        public void detachFromRouter()
        {
            Router.setKeyBoardListener(null);
            setState(ButtonState.NORMAL);
        }
    //---------------------------------implements Input--------------------------------

    private String inputText = ""; public String getInputText() { return inputText; }
        public void inputKey(Character key)
        {
            if(!Character.isISOControl(key))
            {
                inputText += (char)key;
                updateSubNode();
            }
            else if(key == '\b')
            {
                if(inputText.length() == 0)
                    return;
                inputText = inputText.substring(0, inputText.length() - 1);
                updateSubNode();
            }
            else if(key == '\n')
            {
                applyKeyAction('\n');
            }
        }
    @Override 
    protected void updateSubNode()
    {
        subNode.clearElement();
        subNode.addElement(subElements[state.getCode()]);   // 背景层
        if (inputText.length() > 0)
        {
            subNode.addElement(new TextElement(new Rectangle2D.Double(0, 0, 200, 20), 2, inputText));
        }
    }
    //----------------------------------state--------------------------------
    @Override 
    protected void changeState(MouseAction event)
    {
        if (state == ButtonState.FOCUSED)
            return;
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
