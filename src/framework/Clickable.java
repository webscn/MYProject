package framework;

import java.util.List;
import java.util.function.Consumer;
public interface Clickable
{
    public List<Consumer<MouseAction>> getReactions();

    public default void handleMouseAction(MouseAction event)
    {
        updateStateFor(event);
        for (Consumer<MouseAction> reaction : getReactions())
        {
            reaction.accept(event);
        }
    }
    public default void addMouseReaction(Consumer<MouseAction> reaction)
    {
        getReactions().add(reaction);
    }
    public default void updateStateFor(MouseAction event) {}
}
