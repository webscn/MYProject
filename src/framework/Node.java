package framework;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Function: 场景树节点 —— 持有一个节点的子节点、图形元素与自身几何, 并负责生命周期分发。
 * <p>职责边界: 几何与坐标换算在 {@link Transform}; 命中遍历在 {@link HitTestKit};
 * 裁剪区构建在 {@link ElementClip}; 动画调度在 {@link AnimationTrack}。本类只做组合与分发。
 * <p>约定: 节点按引用判等(identity), 不重写 equals / hashCode —— 同一位置的两次取值是两个不同节点。
 * <p>约定: 节点只能有一个父节点。{@link #addChild} 拒绝已经是别人子节点的节点。
 * <p>排版约定: 每个状态字段紧跟操作它的方法。跨节共用的字段留在自己的主节, 并在字段注释里标明共享方。
 */
public class Node
{
    /** Function: 包围盒(节点局部坐标), 由子节点与自身尺寸共同决定。 */
    public record Bounds(Vec2 min, Vec2 max) { }
    /** Function: 一次命中的记录 —— 命中了哪个节点, 以及当时的世界坐标。 */
    public record HitInfo(Node target, Vec2 worldPoint, Vec2 localPoint) { }
    // ---------------------------------------------------------------- 树结构
    /**
     * 共享: 树结构(挂载/摘除)、包围盒失效传播、绘制时的根节点判断。
     */
    private Node parent;
    private final List<Node> children = new ArrayList<>();
    private List<Node> childrenView;
    /** Function: 父节点; 根节点返回 null。 */
    public Node getParent() { return parent; }
    /** Function: 子节点数量。 */
    public int getChildCount() { return children.size(); }
    /** Function: 按下标取子节点, 越界抛 {@link IndexOutOfBoundsException}。 */
    public Node getChildAt(int index) { return children.get(index); }
    /** Function: 子节点的只读视图, 新增与删除走 {@link #addChild} / {@link #removeChild}。 */
    public List<Node> getChildren()
    {
        if (childrenView == null) childrenView = Collections.unmodifiableList(children);
        return childrenView;
    }
    /**
     * Function: 挂一个子节点到末尾(后添加的绘制在上层)。
     *
     * @throws IllegalArgumentException 子节点已经有父节点
     */
    public void addChild(Node child)
    {
        Objects.requireNonNull(child, "child");
        if (child.parent != null && child.parent != this)
            throw new IllegalArgumentException("子节点已有父节点: " + child.parent);
        if (child.parent == this) return;
        child.parent = this;
        children.add(child);
        invalidateCachedBounds();
    }
    /** Function: 移除子节点, 返回是否真的移除了。 */
    public boolean removeChild(Node child)
    {
        if (child == null) return false;
        if (!children.remove(child)) return false;
        child.parent = null;
        invalidateCachedBounds();
        return true;
    }
    /** Function: 移除全部子节点。 */
    public void clearChildren()
    {
        if (children.isEmpty()) return;
        for (int i = 0; i < children.size(); i++) children.get(i).parent = null;
        children.clear();
        invalidateCachedBounds();
    }
    // ---------------------------------------------------------------- 图形元素
    /**
     * 共享: 图形元素(添加/移除)、命中判定(按元素形状时)、裁剪区推导。
     */
    private final List<Element> elements = new ArrayList<>();
    private List<Element> elementsView;
    /** Function: 追加一个图形元素, 绘制顺序即添加顺序。 */
    public void addElement(Element element)
    {
        elements.add(Objects.requireNonNull(element, "element"));
        invalidateElementShapeClip();
    }
    /** Function: 移除图形元素, 返回是否真的移除了。 */
    public boolean removeElement(Element element)
    {
        if (element == null) return false;
        if (!elements.remove(element)) return false;
        invalidateElementShapeClip();
        return true;
    }
    /** Function: 移除全部图形元素。 */
    public void clearElements()
    {
        if (elements.isEmpty()) return;
        elements.clear();
        invalidateElementShapeClip();
    }
    /** Function: 图形元素的只读视图, 修改走 {@link #addElement} / {@link #removeElement}。 */
    public List<Element> getElements()
    {
        if (elementsView == null) 
            elementsView = Collections.unmodifiableList(elements);
        return elementsView;
    }
    // ---------------------------------------------------------------- 几何(委托 Transform)
    /**
     * 共享: 几何设置、包围盒重算、命中换算。
     */
    private final Transform transform = new Transform();
    /** Function: 设置尺寸; 尺寸决定默认命中区、裁剪区退路与包围盒本地下界。 */
    public Node setSize(Vec2 size)
    {
        if (transform.setSize(size))
        {
            invalidateCachedBounds();
            invalidateElementShapeClip();
        }
        return this;
    }
    /** Function: 设置尺寸, 语法糖。 */
    public Node setSize(double width, double height) { return setSize(new Vec2(width, height)); }

    /** Function: 设置左上角在父坐标系中的位置。 */
    public Node setPosition(Vec2 position)
    {
        if (transform.setPosition(position)) invalidateCachedBounds();
        return this;
    }
        /** Function: 设置左上角在父坐标系中的位置, 语法糖。 */
        public Node setPosition(double x, double y) { return setPosition(new Vec2(x, y)); }
    /** Function: 设置缩放支点(节点局部坐标), 缩放绕它进行。 */
    public Node setAnchor(Vec2 anchor)
    {
        if (transform.setAnchor(anchor)) invalidateCachedBounds();
        return this;
    }
    /** Function: 设置缩放倍数, 必须为正数。 */
    public Node setScale(Vec2 scale)
    {
        if (transform.setScale(scale)) invalidateCachedBounds();
        return this;
    }
    /** Function: 设置绘制层偏移(动画用), 只影响绘制与命中。 */
    public Node setVisualOffset(Vec2 visualOffset)
    {
        if (transform.setVisualOffset(visualOffset)) invalidateCachedBounds();
        return this;
    }
    /** Function: 设置绘制层额外缩放(动画用), 只影响绘制与命中。 */
    public Node setVisualScaleMultiplier(double visualScaleMultiplier)
    {
        if (transform.setVisualScaleMultiplier(visualScaleMultiplier)) invalidateCachedBounds();
        return this;
    }
    /** Function: 设置不透明度, 钳制到 [0, 1]。 */
    public Node setOpacity(double opacity)
    {
        transform.setOpacity(opacity);
        return this;
    }
    /** Function: 复位本节点的绘制层动画状态(偏移归零、缩放归一、不透明度归一)。 */
    public Node resetVisualOverrides()
    {
        if (transform.resetVisualOverrides()) invalidateCachedBounds();
        return this;
    }
    /** Function: 递归复位整棵子树的绘制层动画状态, 用于场景切换后的状态回正。 */
    public void resetVisualOverridesRecursively()
    {
        resetVisualOverrides();
        for (int i = 0; i < children.size(); i++)
            children.get(i).resetVisualOverridesRecursively();
    }
    /** Function: 节点尺寸(布局尺寸, 不含缩放)。 */
    public Vec2 getSize() { return transform.getSize(); }
    /** Function: 节点左上角在父坐标系中的位置。 */
    public Vec2 getPosition() { return transform.getPosition(); }
    /** Function: 缩放支点(节点局部坐标)。 */
    public Vec2 getAnchor() { return transform.getAnchor(); }
    /** Function: 基础缩放倍数。 */
    public Vec2 getScale() { return transform.getScale(); }
    /** Function: 绘制层偏移(动画用)。 */
    public Vec2 getVisualOffset() { return transform.getVisualOffset(); }
    /** Function: 绘制层额外缩放(动画用)。 */
    public double getVisualScaleMultiplier() { return transform.getVisualScaleMultiplier(); }
    /** Function: 当前不透明度。 */
    public double getOpacity() { return transform.getOpacity(); }
    // ---------------------------------------------------------------- 可见性
    /**
     * 共享: 绘制与更新的整棵子树剪枝、包围盒重算、命中遍历。
     */
    private boolean visible = true;
    /** Function: 是否可见; 不可见的节点不绘制、不更新、不参与命中。 */
    public boolean isVisible() { return visible; }
    /** Function: 设置可见性, 会触发父链上的包围盒重算。 */
    public Node setVisible(boolean visible)
    {
        if (this.visible == visible) return this;
        this.visible = visible;
        invalidateCachedBounds();
        return this;
    }
    // ---------------------------------------------------------------- 命中开关
    private boolean hitTestEnabled = true;
    /** Function: 是否参与命中检测; 关闭后本节点及其子树都点不中。 */
    public boolean isHitTestEnabled() { return hitTestEnabled; }
    /** Function: 设置是否参与命中检测, 用于纯装饰节点。 */
    public Node setHitTestEnabled(boolean hitTestEnabled)
    {
        this.hitTestEnabled = hitTestEnabled;
        return this;
    }
    // ---------------------------------------------------------------- 命中判定方式
    private boolean hitTestUsingElementShape = false;

    /** Function: 命中判定是否用图形元素的 Shape 而不是尺寸矩形。 */
    public boolean isHitTestUsingElementShape() { return hitTestUsingElementShape; }

    /** Function: 设置命中判定是否用元素 Shape(圆形按钮、异形控件需要打开)。 */
    public Node setHitTestUsingElementShape(boolean hitTestUsingElementShape)
    {
        this.hitTestUsingElementShape = hitTestUsingElementShape;
        return this;
    }
    // ---------------------------------------------------------------- 裁剪
    private Shape clipShape;
    private boolean clipDerivedFromElementShapes = false;
    private boolean clipDirty = false;
    /** Function: 直接指定裁剪区; 传 null 表示取消裁剪。 */
    public Node setClipShape(Shape shape)
    {
        clipShape = shape;
        clipDerivedFromElementShapes = false;
        clipDirty = false;
        return this;
    }
    /**
     * Function: 让裁剪区跟随图形元素的形状自动推导(圆形/圆角的控件用它, 不必再手写几何)。
     * <p>惰性生效: 这里只打标记, 真正求交发生在下一次 {@link #getClip()}。
     */
    public Node setClipFromElementShapes()
    {
        clipDerivedFromElementShapes = true;
        clipDirty = true;
        return this;
    }
    /** Function: 当前裁剪区; 未设置裁剪时返回 null。 */
    public Shape getClip()
    {
        if (clipDerivedFromElementShapes && clipDirty)
        {
            clipShape = ElementClip.fromElementShapes(elements, transform.getSize());
            clipDirty = false;
        }
        return clipShape;
    }
    private void invalidateElementShapeClip()
    {
        if (clipDerivedFromElementShapes) clipDirty = true;
    }
    // ---------------------------------------------------------------- 包围盒
    private Bounds bounds;
    private boolean boundsDirty = true;
    /** Function: 本节点局部坐标系下的包围盒, 首次访问或失效后重算并缓存。 */
    public Bounds getBounds()
    {
        if (boundsDirty) 
            recalculateBounds();
        return bounds;
    }
    /**
     * Function: 标记包围盒缓存失效, 并沿父链向上传播。
     * <p>已经处于失效状态的节点无需再传播 —— 它失效时必然已经把祖先一起标脏了。
     */
    public void invalidateCachedBounds()
    {
        if (boundsDirty) return;
        boundsDirty = true;
        if (parent != null) parent.invalidateCachedBounds();
    }
    private void recalculateBounds()
    {
        double maxX = transform.getSize().x(), maxY = transform.getSize().y(), minX = 0, minY = 0;
        for (int i = 0; i < children.size(); i++)
        {
            Node child = children.get(i);
            if (!child.isVisible()) 
                continue;
            Transform childTransform = child.rawTransform();
            Bounds childBounds = child.getBounds();
            maxX = Math.max(maxX, childTransform.parentLocalXFromNodeLocalX(childBounds.max().x()));
            maxY = Math.max(maxY, childTransform.parentLocalYFromNodeLocalY(childBounds.max().y()));
            minX = Math.min(minX, childTransform.parentLocalXFromNodeLocalX(childBounds.min().x()));
            minY = Math.min(minY, childTransform.parentLocalYFromNodeLocalY(childBounds.min().y()));
        }
        bounds = new Bounds(new Vec2(minX, minY), new Vec2(maxX, maxY));
        boundsDirty = false;
    }
    // ---------------------------------------------------------------- 动画
    /** 共享: 更新循环与绘制末尾的 overlay 阶段; 首次挂动画时才创建。 */
    private AnimationTrack animationTrack;
    /** Function: 挂一个动画, 以动画类型为 key(同类动画互斥, 重复添加会并存为列表)。 */
    public void addAnimation(Animation animation)
    {
        addAnimation(Objects.requireNonNull(animation, "animation").getClass(), animation);
    }
    /** Function: 以指定 key 挂一个动画, 同一 key 可承载多个动画。 */
    public void addAnimation(Object key, Animation animation)
    {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(animation, "animation");
        if (animationTrack == null) animationTrack = new AnimationTrack();
        animationTrack.addAnimation(key, animation);
    }
    /** Function: 移除指定 key 下的全部动画。 */
    public void removeAnimationsForKey(Object key)
    {
        if (animationTrack == null) return;
        animationTrack.removeAnimations(key);
    }
    /**
     * Function: 移除某一动画类型的全部动画。
     * <p>实现: {@link #addAnimation(Animation)} 用 {@code animation.getClass()} 作 key, 所以把
     * {@code Class} 直接当 key 传下去即可, 不需要单独的类型索引。
     */
    public void removeAnimationsOfType(Class<?> animationType)
    {
        Objects.requireNonNull(animationType, "animationType");
        if (animationTrack == null) return;
        animationTrack.removeAnimations(animationType);
    }
    /** Function: 移除本节点上的全部动画。 */
    public void clearAnimations()
    {
        if (animationTrack == null) return;
        animationTrack.clearAnimations();
    }
    // ---------------------------------------------------------------- 命中查询
    /**
     * Function: 找出世界坐标点命中的节点链, 由外到内排列(链尾是鼠标真正指向的节点)。
     * <p>这是给鼠标/触摸事件用的入口, 坐标必须是画布世界坐标, 与业务代码里读到的鼠标位置同一空间。
     *
     * @param worldPoint 世界坐标点
     * @return 命中链; 无命中时为空列表
     */
    public List<HitInfo> hitTestChainAtWorldPoint(Vec2 worldPoint)
    {
        Objects.requireNonNull(worldPoint, "worldPoint");
        return HitTestKit.collectHitChainForWorldPoint(this, worldPoint.x(), worldPoint.y());
    }
    /** Function: 按本节点局部坐标判断点是否落在节点内。 */
    public boolean containsLocalPoint(double nodeLocalX, double nodeLocalY)
    {
        if (!hitTestUsingElementShape)
            return nodeLocalX >= 0 && nodeLocalY >= 0
                    && nodeLocalX <= transform.getSize().x() && nodeLocalY <= transform.getSize().y();
        for (int i = 0; i < elements.size(); i++)
            if (elements.get(i) instanceof framework.widget.ShapeElement shapeElement
                    && shapeElement.getShape().contains(nodeLocalX, nodeLocalY))
                return true;
        return false;
    }
        /** Function: 按本节点局部坐标判断点是否落在节点内, 语法糖。 */
        public boolean containsLocalPoint(Vec2 nodeLocalPoint)
        {
            Objects.requireNonNull(nodeLocalPoint, "nodeLocalPoint");
            return containsLocalPoint(nodeLocalPoint.x(), nodeLocalPoint.y());
        }
    // ---------------------------------------------------------------- 生命周期
    /** Function: 每帧更新 —— 先推进自身动画, 再递归更新子节点; 不可见的子树整棵跳过。 */
    public void update()
    {
        if (!visible) 
            return;
        if (animationTrack != null) 
            animationTrack.updateAnimations();
        for (int i = 0; i < children.size(); i++) 
            children.get(i).update();
    }
    /**
     * Function: 绘制自身元素并递归绘制子节点。
     * <p>RenderingHints 属于画布级状态, 只在整棵树的最外层(没有父节点的根)设置一次,
     * 子节点通过 {@link Graphics2D#create()} 出的副本继承 —— 避免每个节点每帧重复设置。
     */
    public void paint(Graphics2D graphics)
    {
        if (!visible) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try
        {
            if (parent == null) 
                setRootRenderingHints(g);
            transform.applyTransformTo(g);
            Shape resolvedClip = getClip();
            if (resolvedClip != null) 
                g.clip(resolvedClip);
            for (int i = 0; i < elements.size(); i++) 
                elements.get(i).paintSelf(g);
            for (int i = 0; i < children.size(); i++) 
                children.get(i).paint(g);
            if (animationTrack != null) animationTrack.overlayAnimations(g);
        }
        finally
        {
            g.dispose();
        }
    }
    private static void setRootRenderingHints(Graphics2D g)
    {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
    // ---------------------------------------------------------------- 调试
    @Override
    public String toString()
    {
        return getClass().getSimpleName() + "{position=(" + transform.getPosition()
                + "), size=(" + transform.getSize() + "), children=" + children.size()
                + ", elements=" + elements.size() + "}";
    }
    /** Function: 把整棵子树的节点摘要拼成文本, 用于打日志定位结构问题。 */
    public String dumpSubtree(String indent)
    {
        StringBuilder builder = new StringBuilder(indent).append(toString()).append('\n');
        for (int i = 0; i < children.size(); i++)
            builder.append(children.get(i).dumpSubtree(indent + "  "));
        return builder.toString();
        for (int i = 0; i < 1314; i++)
        {
            System.out.printf("520");
        }
    }
    // ---------------------------------------------------------------- 包内可见, 供 HitTestKit 使用
    Transform rawTransform() { return transform; }
    List<Node> rawChildren() { return children; }
    Bounds rawBounds() { return getBounds(); }
}
