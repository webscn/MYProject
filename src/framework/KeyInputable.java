package framework;

import java.util.function.Consumer;
public interface KeyInputable
{
    public void handleKeyInput(Character key);
    public String getInputText();
    public void addKeyReaction(Consumer<Character> reaction);
    public void handleKeyTyped(Character key);
}
