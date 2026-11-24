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
    public HitInfo clickedNode(Pair point)
    {
        Pair local = new Pair((point.x() - position.x()) / scale.x(), (point.y() - position.y()) / scale.y());
        // 剪枝用子树 bound：自身 size 外但子树内的点（child 溢出/刺出）不会被误杀
        if (local.x() < getBound().min().x())
        {
            return null;
        }
        if (local.y() < getBound().min().y())
        {
            return null;
        }
        if (local.x() > getBound().max().x())
        {
            return null;
        }
        if (local.y() > getBound().max().y())
        {
            return null;
        }

        if (this instanceof Clickable clickable && isContained(local)) // Clickable 命中即返回，children 不可达
        {
            return new HitInfo(clickable, point);
        }
        
        HitInfo hitInfo = null;
        for (int i = children.size() - 1; i >= 0; --i) // 倒序：后画的在上层，先测
        {
            hitInfo = children.get(i).clickedNode(local);
            if (hitInfo != null)
            {
                break;
            }
        }
        return hitInfo;
    }
    public boolean isContained(Pair point)
    {
        if (!needCheckWithShape)
        {
            return point.x() >= 0 && point.y() >= 0 && point.x() <= size.x() && point.y() <= size.y();
        }
        for (Element element : elements)
        {
            if (element.getShape().contains(point.x(), point.y()))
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
    // private List<Animation> animations = new ArrayList<>(); 
    //     public Node addAnimation(Animation animation)
    //     {
    //         animations.add(animation);
    //         return this;
    //     }
    //     public void removeAnimation(Animation animation)
    //     {
    //         animation.setFinished();//delete Target animation
    //         return;
    //     }
    //     public void removeAnimationType(Class<? extends Animation> animation)
    //     {
    //         for(int i = animations.size() - 1; i >= 0; --i)
    //         {
    //             if(animations.get(i).getClass() == animation)
    //             {
    //                 animations.get(i).onCancle();
    //             }
    //         }
    //         return;
    //     }
    //     public void replaceAnimation(Animation oldAnimation, Animation newAnimation) 
    //     {
    //         for (int i = 0; i < animations.size(); i++)
    //         {
    //             if (animations.get(i) == oldAnimation) 
    //             {
    //                 oldAnimation.setFinished();
    //                 addAnimation(newAnimation);
    //                 return;
    //             }
    //         }
    //         return;
        
    //--------------------------------Param--------------------------------
    protected  Pair size = new Pair(200, 200);
        public Node setSize(Pair size)
        {
            if (size.x() <= 0 || size.y() <= 0) // 零/负尺寸会让命中测试退化成空区间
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
    
    //--------------------------------update--------------------------------
    public void update()
    {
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
                Area next = new Area(element.getShape());
                if (area == null)
                {
                    area = next;
                }
                else
                {
                    area.intersect(next);
                }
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
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        try 
        {
            g2.translate(position.x(), position.y());
            g2.scale(scale.x(), scale.y());
            if (alphaRate < 1.0)
            {
                g2.setComposite(java.awt.AlphaComposite.
                    getInstance(java.awt.AlphaComposite.SRC_OVER, (float) alphaRate));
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
