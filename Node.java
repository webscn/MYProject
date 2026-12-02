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
        public List<Node> getChildren()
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
    protected boolean boundDirty = true;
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

    protected boolean needCheckWithShape = false;
        public Node setNeedCheckWithShape(boolean b)
        {
            needCheckWithShape = b;
            return this;
        }
    public final record HitInfo(Node target, Pair point)
    {
        public static boolean isTargetSame(HitInfo a, HitInfo b)
        {
            if (a == null && b == null) return true;
            if (a.target == b.target) return true;
            return false;
        }
    }

    public List<HitInfo> hitChain(Pair point)
    {
        List<HitInfo> chain = new ArrayList<>();
        collectHit(point, chain);
        return chain;
    }

    protected void collectHit(Pair point, List<HitInfo> chain)
    {
        if (!exists)
        {
            return;
        }
        Pair local = new Pair((point.x() - position.x()) / scale.x(), (point.y() - position.y()) / scale.y());

        if (local.x() < getBound().min().x() || local.y() < getBound().min().y()
                || local.x() > getBound().max().x() || local.y() > getBound().max().y())
        {
            return;
        }
        if (isContained(local))
        {
            chain.add(new HitInfo(this, point));
        }
        for (int i = 0; i < children.size(); i++)
        {
            children.get(i).collectHit(local, chain);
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
            if (element instanceof ShapeElement shapeElement && shapeElement.getShape().contains(point.x(), point.y()))
            {
                return true;
            }
        }
        return false;
    }

    protected Animator animator = new Animator();
        public Node addAnimation(Animation animation)
        {
            animator.addAnimation(animation);
            return this;
        }
        public Node addAnimation(Object key, Animation animation)
        {
            animator.addAnimation(key, animation);
            return this;
        }
        public void removeAnimation(Object key)
        {
            animator.removeAnimations(key);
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

    protected  Pair size = new Pair(200, 200);
        public Node setSize(Pair size)
        {
            if (size.x() < 0 || size.y() < 0)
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
            if (rate > 1 || rate < 0 || Double.isNaN(rate))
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
    protected Pair visualOffset = new Pair(0, 0);
        public Pair getVisualOffset()
        {
            return visualOffset;
        }
        public Node setVisualOffset(Pair v)
        {
            visualOffset = v;
            return this;
        }
    protected double visualScaleMul = 1;
        public Node setVisualScaleMul(double m)
        {
            if (m <= 0)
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
    protected double visualAlphaMul = 1;
        public Node setVisualAlphaMul(double m)
        {
            if (m < 0)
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

    public Node alignVisual()
    {
        visualOffset = new Pair(0, 0);
        visualScaleMul = 1;
        visualAlphaMul = 1;
        return this;
    }

    public Node alignVisualTree()
    {
        alignVisual();
        for (Node child : children)
        {
            child.alignVisualTree();
        }
        return this;
    }
    protected Pair anchor = new Pair(0, 0);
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
    protected boolean exists = true;
        public boolean getExist()
        {
            return exists;
        }
        public Node setExist(boolean exist)
        {
            this.exists = exist;
            return this;
        }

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

    protected boolean needPaintWithClip = false;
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
                if (!(element instanceof ShapeElement shapeElement))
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
            if (area == null)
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
        if (!exists)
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
            g2.translate(position.x() + visualOffset.x(), position.y() + visualOffset.y());
            g2.translate(anchor.x(), anchor.y());
            g2.scale(scale.x() * visualScaleMul, scale.y() * visualScaleMul);
            g2.translate(-anchor.x(), -anchor.y());
            double alpha = Math.max(0, Math.min(1, alphaRate * visualAlphaMul));
            if (alpha < 1.0)
            {
                g2.setComposite(java.awt.AlphaComposite.
                    getInstance(java.awt.AlphaComposite.SRC_OVER, (float) alpha));
            }

            if (needPaintWithClip)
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
