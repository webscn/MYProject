import java.awt.geom.Ellipse2D;
import java.util.List;
import java.util.function.Consumer;
import java.util.ArrayList;
public class PieceNode extends Node implements Clickable, Focusable
{
        public PieceNode(String glyph, boolean red)
        {
            super();
            redSide = red;
            double d = 52;
            setSize(new Pair(d, d));
            setNeedCheckWithShape(true); // 命中走圆形, 不抢方格外空白; 元素必须挂自己身上
            setAnchor(new Pair(d / 2, d / 2)); // 缩放绕棋子中心: 按压缩小不跑偏, 无需位置补偿
            initSubElements(d);
            TextNode textNode = new TextNode(glyph, 4); // 字: 独立节点, 原点即字心
            textNode.setPosition(new Pair(d / 2, d / 2));
            addChildren(textNode);
        }
    private boolean redSide; public boolean isRedSide() { return redSide; }
    //--------------------------------😊implements--------------------------------
    private List<Consumer<MouseAction>> reactions = new ArrayList<>();
    public List<Consumer<MouseAction>> getReactions()
    {
        return reactions;
    }
    public Button setSubElement(ShapeElement... elements) // 棋子元素内置, 此接口不该被外部调; 签名被 Button 绑死是设计账
    {
        return null;
    }
    //--------------------------------update--------------------------------
    @Override public void update()
    {
        updateShownElements();
        super.update();
    }
    //---------------------------------state--------------------------------
    protected ButtonState state = ButtonState.NORMAL; public ButtonState getState() { return state; }
        public void setState(ButtonState newState)
        {
            if (state == newState)
            {
                return;
            }
            state = newState;
            subDirty = true;
        }
    protected ShapeElement[][] subElements = new ShapeElement[10][];
        protected void initSubElements(double d)
        {
            ShapeElement[] normal = new ShapeElement[]
            {
                new ShapeElement(new Ellipse2D.Double(2, 4, d, d), 7),              // 影
                new ShapeElement(new Ellipse2D.Double(0, 0, d, d), redSide ? 5 : 6) // 面
            };
            ShapeElement[] focused = new ShapeElement[]
            {
                new ShapeElement(new Ellipse2D.Double(2, 4, d, d), 7),
                new ShapeElement(new Ellipse2D.Double(0, 0, d, d), redSide ? 8 : 9) // 聚焦: 深一号
            };
            subElements[ButtonState.NORMAL.getCode()] = normal;
            subElements[ButtonState.PRESSED.getCode()] = normal;  // 按下暂用本色, 想加戏换 key
            subElements[ButtonState.HOVERED.getCode()] = normal;  // 悬停暂用本色
            subElements[ButtonState.DISABLED.getCode()] = normal;
            subElements[ButtonState.FOCUSED.getCode()] = focused;
        }
    protected void updateShownElements()
    {
        if (subDirty)
        {
            clearElement();
            for (ShapeElement element : subElements[state.getCode()])
            {
                addElement(element);
            }
            subDirty = false;
        }
    }
    protected boolean subDirty = true;
    /** Function: 走到 (tr, tc): 真值立即到格, 视觉偏移从旧屏幕位置补间回中性
     *  <p>Caller: GameSystem.moveJudge */
    public void moveTo(int tr, int tc)
    {
        Pair target = new Pair(BoardNode.PAD + (int) BoardNode.gridX(tc) - 26, BoardNode.PAD + (int) BoardNode.gridY(tr) - 26); // 格心 −26 = 元素框左上角
        Pair screen = getPosition().add(getVisualOffset()); // 现在实际画在哪(真值+视觉): 换真值时必须保持这个点不动
        removeAnimation(PairTween.class); // 旧滑行作废: 之后的量全部按当前视觉值重算, 不叠加
        setPosition(target); // 真值先到位: 命中框/cellOf/撒点当场就在目标格
        setVisualOffset(screen.sub(target)); // 视觉偏移 = 原屏幕位 − 新真值: 视觉滞后到 0 即完成滑行
        addAnimation(new PairTween(this::getVisualOffset, this::setVisualOffset, new Pair(0, 0), 20).by(Easing.EASE_OUT_QUAD));
    }
    public void changeState(MouseAction event)
    {
        if (state == ButtonState.FOCUSED) // 聚焦是选择态, 悬停进出和松开都不打断
        {
            return;
        }
        switch (event.action())
        {
            case MouseActionType.ENTER:
                setState(ButtonState.HOVERED);
                break;
            case MouseActionType.LRELEASE:
                setState(ButtonState.HOVERED); // 松开时鼠标还在棋子上, 和 Button 同理由
                break;
            case MouseActionType.EXIT:
                setState(ButtonState.NORMAL);
                break;
            case MouseActionType.LPRESS:
                setState(ButtonState.PRESSED);
                break;
            default:
                break;
        }
        return;
    }
    
}