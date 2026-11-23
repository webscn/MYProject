import java.util.function.Consumer;
public interface Clickable 
{
    public void applyReaction(MouseAction event);
    public void addReacton(Consumer<MouseAction> reaction);   
    public Button setSubElement(Element... element);
}