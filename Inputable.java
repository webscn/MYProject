import java.util.function.Consumer;
public interface Inputable 
{
    public void inputKey(Character key);
    public String getInputText();
    public void addKeyReaction(Consumer<Character> reaction);
    public void applyKeyAction(Character key);
    public void attachToRouter();
    public void detachFromRouter();
}