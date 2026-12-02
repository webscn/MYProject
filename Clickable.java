import java.util.List;
import java.util.function.Consumer;
public interface Clickable
{
    public List<Consumer<MouseAction>> getReactions();

    public default void applyReaction(MouseAction event)
    {
        changeState(event);
        for (Consumer<MouseAction> reaction : getReactions())
        {
            reaction.accept(event);
        }
    }
    public default void addReacton(Consumer<MouseAction> reaction)
    {
        getReactions().add(reaction);
    }
    public default void changeState(MouseAction event) {}
}
