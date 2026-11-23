import java.awt.Font;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.awt.event.KeyEvent;
public final class TextBoxNode extends Button implements Inputable
{
    public TextBoxNode()
    {
        addChildren(textContaine);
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
    //---------------------------------implements Input--------------------------------
    public void attachToRouter()
    {
        Router.setKeyBoardListener(this);
    }
    public void detachFromRouter()
    {
        Router.setKeyBoardListener(null);
    }
    private Node textContaine = new Node();
    private String inputText = ""; public String getInputText() { return inputText; }
        public void inputKey(Character key)
        {
            if(!Character.isISOControl(key))
            {
                inputText += (char)key;
                updateShownInput();
            }
            else if(key == '\b')
            {
                if(inputText.length() == 0)
                    return;
                inputText = inputText.substring(0, inputText.length() - 1);
                updateShownInput();
            }
            else if(key == '\n')
            {
                applyKeyAction('\n');
            }
        }
    private void updateShownInput()
    {
        textContaine.clearElement();
        if (inputText.length() == 0) 
            return;
        textContaine.addElement(new TextElement(new Rectangle2D.Double(0, 0, 200, 20), 0, inputText));
    }
}
