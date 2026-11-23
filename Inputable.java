import java.util.function.Consumer;
public interface Inputable 
{
    public void inputKey(int key);
    public String getInputText();
    public void addKeyReaction(Consumer<Integer> reaction);
    public void applyKeyAction(Integer key);
}