import java.util.ArrayList;
import java.util.List;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.RenderingHints;
public class Node 
{
    public Node()
    {
    }
    //--------------------------------Element--------------------------------
    private List<Element> elements = new ArrayList<>();
    public Node addElement(Element element)
    {
        elements.add(element);
        return this;
    }
    public void clearElement()
    {
        elements.clear();
    }
    public void removeElement(Element element)
    {
        elements.remove(element);
    }
    //--------------------------------Node--------------------------------
    private List<Node> children = new ArrayList<>();
    private Node parent = null;
        private void setParent(Node parent)
        {
            this.parent = parent;
        }
        public Node addChildren(Node child)
        {
            child.setParent(this);
            children.add(child);
            return this;
        }
        public List<Node> getChildren() // 只读用途: 进场淡入要按绘制序错峰, 不做结构修改
        {
            return children;
        }
        public Node clearChildren()
        {
            for (Node child : children) 
            {
                child.setParent(null);
            }
            children.clear();
            return this;
        }
        public Node removeChildren(Node child)
        {
            child.setParent(null);
            children.remove(child);
            return this;
        }
    //-------------------------------Bound--------------------------------
    protected record BoundPair(Pair min, Pair max){}
    protected BoundPair bound; 
        public BoundPair getBound()
        { 
            if (boundDirty)
            {
                reCaculateBound();
            }
            return bound;
        }
        private BoundPair reCaculateBound()
        {
            double maxX = size.x(), maxY = size.y(), minX = 0, minY = 0;
            for(Node child : children)
            {
                BoundPair childBound = child.getBound();
                maxX = Math.max(maxX, childBound.max().x() * child.getScale().x() + child.getPosition().x());
                maxY = Math.max(maxY, childBound.max().y() * child.getScale().y() + child.getPosition().y());
                minX = Math.min(minX, childBound.min().x() * child.getScale().x() + child.getPosition().x());
                minY = Math.min(minY, childBound.min().y() * child.getScale().y() + child.getPosition().y());
            }
            bound = new BoundPair(new Pair(minX, minY), new Pair(maxX, maxY));
            boundDirty = false;
            return bound;
        }   
    protected boolean boundDirty = true; // 是否需要重新计算bound 
        public void setBoundDirty()
        {
            if (boundDirty)
            {
                return;
            }
            boundDirty = true;
            if (parent != null)
            {
                parent.setBoundDirty();
            }
            return;
        }
    //--------------------------------Click--------------------------------
    protected boolean needCheckWithShape = false; // false=按size矩形判断 true=逐个Element形状判断
        public Node setNeedCheckWithShape(boolean b)
        {
            needCheckWithShape = b;
            return this;
        }
    public final record HitInfo(Clickable target, Pair point) 
    {
        public static boolean isTargetSame(HitInfo a, HitInfo b)
        {
            if (a == null && b == null) return true;
            if (a.target == b.target) return true;
            return false;
        }
    }
    /** Function: 收集这条射线命中的全部可点节点, 按绘制序(底→顶)排列, 末端=最上层=真正目标
     *  <p>Caller: Router.routeMouseAction */
    public List<HitInfo> clickedChain(Pair point)
    {
        List<HitInfo> chain = new ArrayList<>();
        collectClicked(point, chain);
        return chain;
    }
    /** Function: 命中收集: 自身先入链(先画), 再按 children 顺序下潜(后画在后), 不 break
     *  不 break 的理由: 棋盘是棋子的兄弟节点而非父节点, 中途 break 会让棋盘收不到鼠标位置
     *  <p>Caller: clickedChain / 父节点 collectClicked */
    protected void collectClicked(Pair point, List<HitInfo> chain)
    {
        if (!exists) // 隐身节点不可点: 漏这条=看不见却能触发反应
        {
            return;
        }
        Pair local = new Pair((point.x() - position.x()) / scale.x(), (point.y() - position.y()) / scale.y());
        // 剪枝用子树 bound：自身 size 外但子树内的点（child 溢出/刺出）不会被误杀
        if (local.x() < getBound().min().x() || local.y() < getBound().min().y()
                || local.x() > getBound().max().x() || local.y() > getBound().max().y())
        {
            return;
        }
        if (this instanceof Clickable clickable && isContained(local)) // 非 Clickable 只当通道, 不占链位
        {
            chain.add(new HitInfo(clickable, point)); // point 是父空间坐标
        }
        for (int i = 0; i < children.size(); i++) // 正序 = 绘制序: 先画的先入链
        {
            children.get(i).collectClicked(local, chain);
        }
    }
    public boolean isContained(Pair point)
    {
        if (!needCheckWithShape)
        {
            return point.x() >= 0 && point.y() >= 0 && point.x() <= size.x() && point.y() <= size.y();
        }
        for (Element element : elements)
        {
            if (element instanceof ShapeElement shapeElement && shapeElement.getShape().contains(point.x(), point.y())) // TextElement 无形状, 不参与命中
            {
                return true;
            }
        }
        return false;
    }
    //--------------------------------animation--------------------------------
    protected Animator animator = new Animator();
        public Node addAnimation(Animation animation)
        {
            animator.addAnimation(animation);
            return this;
        }
        public void removeAnimation(Class<?> classType)
        {
            animator.removeAnimations(classType);
        }
        public void clearAnimations()
        {
            animator.clearAnimations();
        }
        protected void updateAnimations()
        {
            animator.updateAnimations();
        }
        protected void overlayAnimations(Graphics2D g)
        {
            animator.overlayAnimations(g);
        }
    //--------------------------------Param--------------------------------
    protected  Pair size = new Pair(200, 200);
        public Node setSize(Pair size)
        {
            if (size.x() < 0 || size.y() < 0) // 负尺寸非法; 0 合法(TextNode 纯文字节点命中框收成一点)
            {
                return this;
            }
            this.size = size;
            setBoundDirty();
            return this;
        }
        public Pair getSize()
        {
            return size;
        }
    protected double alphaRate = 1; 
        public Node setAlphaRate(double rate)
        {
            if (rate > 1 || rate < 0 || Double.isNaN(rate)) // NaN 跟任何比较都是 false，必须单独拦
            {
                return this;
            }
            alphaRate = rate;
            return this;
        }
        public double getAlphaRate()
        {
            return alphaRate;
        }
    protected Pair scale = new Pair(1, 1);
        public Node setScale(Pair scale)
        {
            if (scale.x() <= 0 || scale.y() <= 0)
            {
                return this;
            }
            this.scale = scale;
            setBoundDirty();
            return this;
        }
        public Pair getScale()
        {
            return scale;
        }
    protected Pair visualOffset = new Pair(0, 0); // 视觉通道-偏移: 特效动画写这里, 中性值 0, 逻辑看不见
        public Pair getVisualOffset()
        {
            return visualOffset;
        }
        public Node setVisualOffset(Pair v)
        {
            visualOffset = v;
            return this;
        }
    protected double visualScaleMul = 1; // 视觉通道-缩放乘数: 特效动画写这里, 中性值 1, 实际缩放 = scale×mul
        public Node setVisualScaleMul(double m)
        {
            if (m <= 0) // 非正乘数造出奇异变换, 拒收
            {
                return this;
            }
            visualScaleMul = m;
            return this;
        }
        public double getVisualScaleMul()
        {
            return visualScaleMul;
        }
    protected double visualAlphaMul = 1; // 视觉通道-透明度乘数: 特效动画写这里, 中性值 1, 实际透明度 = alphaRate×mul
        public Node setVisualAlphaMul(double m)
        {
            if (m < 0) // 负乘数无意义, 拒收; 越界交给 paint 合成处钳
            {
                return this;
            }
            visualAlphaMul = m;
            return this;
        }
        public double getVisualAlphaMul()
        {
            return visualAlphaMul;
        }
    /** Function: 视觉归真: 视觉通道打回中性(偏移 0 / 缩放 1 / 透明 1), 屏幕即刻回到真值
     *  <p>Caller: 复位、打断补间后需要"当场对齐"的场合; 不碰真值, 不碰动画 */
    public Node alignVisual()
    {
        visualOffset = new Pair(0, 0);
        visualScaleMul = 1;
        visualAlphaMul = 1;
        return this;
    }
    /** Function: 视觉归真并递归子树: 棋子的字是子节点, 一起归位
     *  <p>Caller: GameSystem.resetGame */
    public Node alignVisualTree()
    {
        alignVisual();
        for (Node child : children)
        {
            child.alignVisualTree();
        }
        return this;
    }
    protected Pair anchor = new Pair(0, 0); // 缩放锚点: 缩放绕该点进行, 默认 (0,0) 左上角语义不变
        public Node setAnchor(Pair a)
        {
            anchor = a;
            return this;
        }
        public Pair getAnchor()
        {
            return anchor;
        }
    protected Pair position = new Pair(0, 0);
        public Node setPosition(Pair position)
        {
            this.position = position;
            setBoundDirty();
            return this;
        }
        public Pair getPosition()
        {
            return position;
        }
    protected boolean exists = true; // 节点存亡: false 时 paint/update 全跳, 点击命中直接 return null
        public boolean getExist()
        {
            return exists;
        }
        public Node setExist(boolean exist)
        {
            this.exists = exist;
            return this;
        }
    //--------------------------------update--------------------------------
    public void update()
    {
        if (!exists)
        {
            return;
        }
        updateAnimations();
        for(Node child : children)
        {
            child.update();
        }
    }
    //--------------------------------paint--------------------------------
    protected boolean needPaintWithClip = false; // true=绘制时把子内容裁剪到节点矩形
        public Node setNeedPaintWithClip(boolean b)
        {
            needPaintWithClip = b;
            return this;
        }
    private Shape clip = null;public Shape getClip() { return clip; }
        public Node setClip()
        {
            if (elements.isEmpty())
            {
                clip = new Rectangle2D.Double(0, 0, size.x(), size.y());
                return this;
            }
            Area area = null;
            for (Element element : elements)
            {
                if (!(element instanceof ShapeElement shapeElement)) // TextElement 无形状, 不参与交集
                {
                    continue;
                }
                Area next = new Area(shapeElement.getShape());
                if (area == null)
                {
                    area = next;
                }
                else
                {
                    area.intersect(next);
                }
            }
            if (area == null) // 全是文字类元素时交集为空, 兜底成 0..size 矩形, 防 g2.clip(null) NPE
            {
                clip = new Rectangle2D.Double(0, 0, size.x(), size.y());
                return this;
            }
            clip = area;
            return this;
        }
        public Node setClip(Shape clip)
        {
            this.clip = clip;
            return this;
        }
    public void paint(Graphics2D g)
    {
        if (!exists) // 子树一起消失, 不用逐个设
        {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        try 
        {
            g2.translate(position.x() + visualOffset.x(), position.y() + visualOffset.y()); // 真值+视觉偏移: 特效动画只写视觉通道
            g2.translate(anchor.x(), anchor.y()); // 缩放锚点夹心: 绕 anchor 缩放, 默认 (0,0) 语义不变
            g2.scale(scale.x() * visualScaleMul, scale.y() * visualScaleMul); // 真值×视觉乘数
            g2.translate(-anchor.x(), -anchor.y());
            double alpha = Math.max(0, Math.min(1, alphaRate * visualAlphaMul)); // 真值×视觉乘数, 合成器拒收越界 alpha
            if (alpha < 1.0)
            {
                g2.setComposite(java.awt.AlphaComposite.
                    getInstance(java.awt.AlphaComposite.SRC_OVER, (float) alpha));
            }

            if (needPaintWithClip) // 裁剪到自身矩形: 溢出内容(Ripple 等)不画出边界
            {
                g2.clip(clip);
            }
            
            for (Element element : elements)
            {
                if (element != null)
                    element.paintSelf(g2);
            }
            for (Node child : children) 
            {
                child.paint(g2);
            }
            overlayAnimations(g2); 
        } 
        finally 
        {
            g2.dispose();
        }
    }
}
