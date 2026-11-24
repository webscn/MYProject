import java.awt.geom.Ellipse2D;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
public class GameSystem 
{
    private Node root;
    private Node branch;
    private Node leaf;
    private Button button;
    private TextBoxNode textBox;
    private GameSystem()
    {
        buildScene();
    }
    static GameSystem gameSystem = new GameSystem();
    public static GameSystem getInstance()
    {
        return gameSystem;
    }
    private Node buildPiece(String glyph, boolean red, Pair position)
    {
        double d = 52;                       // 半径 26 的直径,对应 Theme 里的棋子规格
        Node piece = new Node();
        piece.setSize(new Pair(d, d)).setPosition(position);
        piece.setNeedCheckWithShape(true);   // 命中走圆形,不抢方格外空白
        piece.addElement(new Element(new Ellipse2D.Double(2, 4, d, d), 7));           // 影
        piece.addElement(new Element(new Ellipse2D.Double(0, 0, d, d), red ? 5 : 6));  // 面
        piece.addElement(new TextElement(new Rectangle2D.Double(0, 0, d, d), 4, glyph));// 字
        return piece;
    }
    private void buildScene()
    {
        root = new Node();
        branch = new Node();
        leaf = new Node();
        root.addChildren(branch);
        branch.addChildren(leaf);
        root.addElement(new Element(new Rectangle(0, 0, 200, 200), 0));
        branch.setSize(new Pair(100, 100));
        branch.addElement(new Element(new Rectangle(0, 0, 100, 100), 1));
        leaf.setSize(new Pair(50, 50)).setPosition(new Pair(10, 10)).setScale(new Pair(2, 2));
        leaf.addElement(new Element(new Ellipse2D.Double(0, 0, 40, 40), 2));
        leaf.addElement(new Element(new Rectangle(30, 30, 15, 15), 3));
        button = new Button();
        root.addChildren(button);
        button.setSize(new Pair(60, 30));
        button.setPosition(new Pair(120, 150));
        button.setNeedPaintWithClip(true); // 涟漪裁剪: overlay 画在其后被自动裁进按钮矩形
        button.setClip();                  // clip 为 null 时 g2.clip(null) 是 NPE; button 自身无元素 → 走 0..size 矩形兜底
        button.setSubElement
        (
            new Element(new Rectangle(0, 0, 60, 30), 1), // NORMAL 红
            new Element(new Rectangle(0, 0, 60, 30), 3), // PRESSED 绿
            new Element(new Rectangle(0, 0, 60, 30), 2)  // HOVERED 蓝
        );
        button.addReacton(action ->
        {
            if (action.action() == MouseActionType.LPRESS)
            {
                leaf.removeAnimation(PairTween.class); // 类型化清理: 只清移动, 不殃及涟漪
                leaf.addAnimation(new PairTween(leaf::getPosition, leaf::setPosition, new Pair(40, 10), 40));
                button.removeAnimation(RippleOverlay.class); // 先清后加: 连点不叠涟漪
                Pair center = action.position().sub(button.getPosition()); // 父空间点 → 按钮局部空间
                //TODO 根据中心点和按钮节点宽高计算适当的目标半径, 
                button.addAnimation(new RippleOverlay(() -> 0, center, 60, 30, 5)); // from=0, toRadium=60
            }
            else if (action.action() == MouseActionType.LRELEASE)
            {
                leaf.removeAnimation(PairTween.class);
                leaf.addAnimation(new PairTween(leaf::getPosition, leaf::setPosition, new Pair(10, 10), 40));
            }
        });
        textBox = new TextBoxNode();
        root.addChildren(textBox);
        textBox.setSize(new Pair(200, 20));
        textBox.setPosition(new Pair(150, 210)); // 根方块(0..200)下方，canvas 500×400 内
        textBox.setSubElement
        (
            new Element(new Rectangle(0, 0, 200, 20), 1), // NORMAL 蓝
            new Element(new Rectangle(0, 0, 200, 20), 3), // PRESSED 绿
            new Element(new Rectangle(0, 0, 200, 20), 3), // HOVERED 绿
            new Element(new Rectangle(0, 0, 200, 20), 0),  // DISABLED 红
            new Element(new Rectangle(0, 0, 200, 20), 0)  // FOCUSED 红
        );
        textBox.attachToRouter();
        root.addChildren(buildPiece("帥", true,  new Pair(240, 60)));
        root.addChildren(buildPiece("將", false, new Pair(310, 60)));
    }
    public void update()
    {
        root.update();
    }
    public void paint(Graphics2D g)
    {
        root.paint(g);
    }
    public Node getRoot()
    {
        return root;
    }
}