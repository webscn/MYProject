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
    List<Consumer<Integer>> enterReaction = new ArrayList<>();
        public void addKeyReaction(Consumer<Integer> key)
        {
            enterReaction.add(key);
        }
        public void applyKeyAction(Integer key)
        {
            for (Consumer<Integer> reaction : enterReaction)
            {
                reaction.accept(key);
            }
        }
    //---------------------------------implements Input--------------------------------
    private Node textContaine = new Node();
    private String inputText = ""; public String getInputText() { return inputText; }
        public void inputKey(int key)
        {
            if(KeyEvent.VK_A <= key || key <= KeyEvent.VK_Z)
            {
                inputText += (char)key;
                updateShownInput();
            }
            else if(key == KeyEvent.VK_BACK_SPACE)
            {
                inputText = inputText.substring(0, inputText.length() - 1);
                updateShownInput();
            }
            else if(key == KeyEvent.VK_ENTER)
            {
                // TODO: 2021/12/29
            }
        }

    private void updateShownInput()
    {
        if (inputText.length() == 0) 
            return;
        textContaine.clearElement();
        // textContaine.addElement(new TextElement(Rectangle2D.Double(0, 0, 200, 20), 0, inputText, ))//TODO: 2026/9/18 帮我填下参数
    }
}
