import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
public class DeskNode extends Node implements Clickable // 铺满画面的底衬: 棋盘的父节点, 只接"谁都没接住"的点击
{
    private final List<Consumer<MouseAction>> reactions = new ArrayList<>();
    public DeskNode(int width, int height)
    {
        super();
        setSize(new Pair(width, height)); // 铺满窗口: 空白处才有命中框
        setPosition(new Pair(0, 0)); // 必须是单位变换: 子节点(棋盘)坐标依赖它
        addElement(new ShapeElement(new Rectangle(0, 0, width, height), 13)); // key 13: 比棋盘浅一点的底衬
    }
    public List<Consumer<MouseAction>> getReactions()
    {
        return reactions;
    }
    public Button setSubElement(ShapeElement... elements) // Clickable 签名被 Button 绑死: 底衬没有状态子元素, 交白卷
    {
        return null;
    }
}
