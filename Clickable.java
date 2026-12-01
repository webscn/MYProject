import java.util.List;
import java.util.function.Consumer;
public interface Clickable
{
    public List<Consumer<MouseAction>> getReactions(); // 存储: default 实现的数据源, 实现方持表返回
    public Button setSubElement(ShapeElement... element);
    //--------------------------------😊reaction--------------------------------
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
    public default void changeState(MouseAction event) {} // 无状态外观的点击目标默认空; 有状态子类(Button/PieceNode)覆写
}
