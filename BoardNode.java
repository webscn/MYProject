import java.awt.geom.Line2D;
import java.util.List;
import java.util.function.Consumer;
import java.util.ArrayList;
public class BoardNode extends Node implements Clickable
{
    public static final int CELL = 62;
    public static final int PAD = 26;
    public static final int MARGIN = 36;
    private final List<Line2D> gridLines = new ArrayList<>(); // 只给揭示动画采样用; 绘制仍是下面的 LineElement
    private Pair mouseWorld = null; // 棋盘局部坐标; null = 鼠标不在棋盘上
    public BoardNode()
    {
        super();
        int w = MARGIN * 2 + CELL * 8;
        int h = MARGIN * 2 + CELL * 9;
        setSize(new Pair(w, h));
        setPosition(new Pair(PAD, PAD));
        buildElements(w, h);
        addReacton(this::onMouse); // 输入走 Clickable 侧事件, 不向 Router 额外注册
        addAnimation(new GridRevealOverlay(this::getMouseWorld, gridLines, 20).by(Easing.EASE_OUT_QUAD)); // 常驻: 只在 overlay 里画光斑
    }
    public Pair getMouseWorld()
    {
        return mouseWorld;
    }
    /** Function: 记鼠标位置(父空间 → 棋盘局部); 链上任何事件都算"指针在棋盘上"
     *  <p>Caller: Router 的链上广播(末端真实事件 + 非末端 NONE) */
    private void onMouse(MouseAction action)
    {
        if (action.action() == MouseActionType.EXIT) // 整条链都掉出去时才会收到
        {
            mouseWorld = null;
            return;
        }
        mouseWorld = new Pair((action.x() - getPosition().x()) / getScale().x(),
                              (action.y() - getPosition().y()) / getScale().y()); // 与命中测试同一套逆变换
    }
    public static double gridX(int col){return MARGIN + col * CELL;} // 格坐标(col) → 本节点空间像素
    public static double gridY(int row){return MARGIN + row * CELL;} // 格坐标(row) → 本节点空间像素
    //--------------------------------build--------------------------------
    private void buildElements(int w, int h)
    {
        addElement(new ShapeElement(new java.awt.Rectangle.Double(0, 0, w, h), 4));
        for (int r = 0; r < 10; r++)
        {
            gridLine(gridX(0), gridY(r) + 0.5, gridX(8), gridY(r) + 0.5); // +0.5: 1px 线压满一像素行
        }
        for (int c = 0; c < 9; c++)
        {
            double x = gridX(c) + 0.5;
            if (c == 0 || c == 8)
            {
                gridLine(x, gridY(0), x, gridY(9));
            }
            else
            {
                gridLine(x, gridY(0), x, gridY(4)); // 河界处断开: 竖线不许穿过楚河汉界
                gridLine(x, gridY(5), x, gridY(9));
            }
        }
        gridLine(gridX(3), gridY(0), gridX(5), gridY(2)); // 上九宫斜线×2
        gridLine(gridX(5), gridY(0), gridX(3), gridY(2));
        gridLine(gridX(3), gridY(7), gridX(5), gridY(9)); // 下九宫斜线×2
        gridLine(gridX(5), gridY(7), gridX(3), gridY(9));
        double riverY = (gridY(4) + gridY(5)) / 2.0; // 河界文字锚点: 行 4 与行 5 正中间
        addElement(new TextElement(new TextShape("楚 河", new Pair(gridX(2), riverY)), 10));
        addElement(new TextElement(new TextShape("漢 界", new Pair(gridX(6), riverY)), 10));
    }
    /** Function: 一条网格线: 登记几何(给动画采样) + 画底灰(LineElement)
     *  <p>Caller: buildElements */
    private void gridLine(double x1, double y1, double x2, double y2)
    {
        gridLines.add(new Line2D.Double(x1, y1, x2, y2));
        addElement(new LineElement(x1, y1, x2, y2, 20, 1f));
    }
    //--------------------------------😊implements--------------------------------
    private List<Consumer<MouseAction>> reactions = new ArrayList<>();
    public List<Consumer<MouseAction>> getReactions()
    {
        return reactions;
    }
    public Button setSubElement(ShapeElement... elements) // 棋盘元素内置; 签名被 Button 绑死是设计账
    {
        return null;
    }
    public Pair pointToCell(Pair point)
    {
        int c = (int) Math.round((point.x() - MARGIN) / (double) CELL);
        int r = (int) Math.round((point.y() - MARGIN) / (double) CELL);
        if (c < 0 || c > 8 || r < 0 || r > 9)
        {
            return null;
        }
        double dx = point.x() - gridX(c);
        double dy = point.y() - gridY(r);
        if (Math.sqrt(dx * dx + dy * dy) > 31) // md 命中半径
        {
            return null;
        }
        return new Pair(c, r);
    }
}
