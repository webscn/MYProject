package framework;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.util.Objects;

/**
 * Function: 单个节点的几何状态与坐标空间换算 —— 尺寸、位置、锚点、缩放、动画偏移、不透明度。
 * <p>坐标约定: {@code position} 是父节点局部坐标系里的左上角; {@code anchor} 是子节点局部坐标系里
 * 的支点, 缩放绕它进行; {@code visualOffset} / {@code visualScaleMultiplier} 属于绘制层动画,
 * 只影响绘制与命中, 不参与布局。
 * <p>约定: 所有 setter 返回「值是否真的发生了变化」。调用方据此决定要不要让父链上的包围盒缓存失效,
 * 避免每次赋值都触发重算。
 * <p>约定: 非法输入不修改状态, 返回 false。唯一例外是 {@link #setOpacity(double)}, 它把值钳制到
 * [0, 1] —— 缓动函数会过冲到区间外, 钳制是预期行为而不是错误。
 * <p>排版约定: 每个状态字段紧跟操作它的方法; 跨字段的计算与映射方法集中在文件末尾。
 */
public final class Transform
{
    // ---------------------------------------------------------------- 不透明度

    private double opacity = 1;
        public double getOpacity() { return opacity; }
        /**Function: 设置不透明度,钳制到 [0, 1]; 1 表示完全不透明. */
        public boolean setOpacity(double opacity)
        {
            if (!isFinite(opacity)) 
                return false;
            double clamped = Math.max(0, Math.min(1, opacity));
            if (this.opacity == clamped) //无效改动
                return false;
            this.opacity = clamped;
            return true;
        }
    // ---------------------------------------------------------------- 尺寸
    private Vec2 size = new Vec2(0, 0);
        public Vec2 getSize() { return size; }
        /** Function: 设置节点自身尺寸, 用于裁剪、包围盒与默认命中区; 拒绝负数与非有限值。 */
        public boolean setSize(Vec2 size)
        {
            Objects.requireNonNull(size, "size");
            if (!isFinite(size.x()) || !isFinite(size.y()) || size.x() < 0 || size.y() < 0) return false;
            if (this.size.equals(size)) return false;
            this.size = size;
            return true;
        }
    // ---------------------------------------------------------------- 缩放
    private Vec2 scale = new Vec2(1, 1);
    /** Function: 设置缩放倍数; 拒绝非正数与非有限值(负缩放需要翻转语义, 本类不支持)。 */
    public boolean setScale(Vec2 scale)
    {
        Objects.requireNonNull(scale, "scale");
        if (!isPositive(scale.x()) || !isPositive(scale.y())) return false;
        if (this.scale.equals(scale)) return false;
        this.scale = scale;
        return true;
    }
    /** Function: 基础缩放倍数。 */
    public Vec2 getScale() { return scale; }
    /** Function: 基础缩放 × 绘制层缩放的乘积, 语义是「含动画的总缩放」。 */
    public Vec2 getTotalScale() { return scale.mul(visualScaleMultiplier); }
        private double getTotalScaleX() { return scale.x() * visualScaleMultiplier; }
        private double getTotalScaleY() { return scale.y() * visualScaleMultiplier; }
    // ---------------------------------------------------------------- 锚点
    private Vec2 anchor = new Vec2(0, 0);
    /** Function: 缩放支点(节点局部坐标)。 */
    public Vec2 getAnchor() { return anchor; }
    /** Function: 设置缩放支点(节点局部坐标); 拒绝非有限值。 */
    public boolean setAnchor(Vec2 anchor)
    {
        Objects.requireNonNull(anchor, "anchor");
        if (!isFinite(anchor.x()) || !isFinite(anchor.y())) return false;
        if (this.anchor.equals(anchor)) return false;
        this.anchor = anchor;
        return true;
    }
    // ---------------------------------------------------------------- 位置
    private Vec2 position = new Vec2(0, 0);
    /** Function: 节点左上角在父坐标系中的位置。 */
    public Vec2 getPosition() { return position; }
    /** Function: 设置节点在父坐标系中的位置(左上角); 拒绝非有限值。 */
    public boolean setPosition(Vec2 position)
    {
        Objects.requireNonNull(position, "position");
        if (!isFinite(position.x()) || !isFinite(position.y())) return false;
        if (this.position.equals(position)) return false;
        this.position = position;
        return true;
    }
    // ---------------------------------------------------------------- 绘制层偏移

    private Vec2 visualOffset = new Vec2(0, 0);
    /** Function: 绘制层偏移, 只影响绘制与命中。 */
    public Vec2 getVisualOffset() { return visualOffset; }
    /** Function: 设置绘制层偏移, 供动画使用; 不改变布局位置。拒绝非有限值。 */
    public boolean setVisualOffset(Vec2 visualOffset)
    {
        Objects.requireNonNull(visualOffset, "visualOffset");
        if (!isFinite(visualOffset.x()) || !isFinite(visualOffset.y())) return false;
        if (this.visualOffset.equals(visualOffset)) return false;
        this.visualOffset = visualOffset;
        return true;
    }
    // ---------------------------------------------------------------- 绘制层缩放
    private double visualScaleMultiplier = 1;
    /** Function: 绘制层额外缩放, 只影响绘制与命中。 */
    public double getVisualScaleMultiplier() { return visualScaleMultiplier; }
    /** Function: 设置绘制层额外缩放, 供动画使用(只允许正数, 弹性缓动的过冲必须由调用方自行裁剪)。 */
    public boolean setVisualScaleMultiplier(double visualScaleMultiplier)
    {
        if (!isPositive(visualScaleMultiplier)) return false;
        if (this.visualScaleMultiplier == visualScaleMultiplier) return false;
        this.visualScaleMultiplier = visualScaleMultiplier;
        return true;
    }
    // ---------------------------------------------------------------- 跨字段操作
    /** Function: 把绘制层动画偏移与缩放复位(不透明度一并复位), 用于动画结束后的状态回正。 */
    public boolean resetVisualOverrides()
    {
        boolean changed = false;
        changed |= setVisualOffset(new Vec2(0, 0));
        changed |= setVisualScaleMultiplier(1);
        changed |= setOpacity(1);
        return changed;
    }
    /**
     * Function: 把本节点的几何状态压到画布上。调用顺序即 Java2D 的变换叠加顺序,
     * 后压入的变换先作用于点: translate(位置) -> translate(锚点) -> scale -> translate(-锚点)。
     */
    public void applyTransformTo(Graphics2D graphics)
    {
        Objects.requireNonNull(graphics, "graphics");
        graphics.translate(position.x() + visualOffset.x(), position.y() + visualOffset.y());
        graphics.translate(anchor.x(), anchor.y());
        graphics.scale(getTotalScaleX(), getTotalScaleY());
        graphics.translate(-anchor.x(), -anchor.y());
        double effectiveOpacity = getOpacity();
        if (effectiveOpacity < 1.0)
            graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) effectiveOpacity));
    }
    // ---------------------------------------------------------------- 坐标空间映射
    /** Function: 父局部坐标 -> 本节点局部坐标。 */
    public Vec2 nodeLocalFromParentLocal(double parentLocalX, double parentLocalY)
    {
        return new Vec2(nodeLocalXFromParentLocalX(parentLocalX), nodeLocalYFromParentLocalY(parentLocalY));
    }
    /** Function: 父局部坐标 -> 本节点局部坐标, 是 {@link #applyTransformTo} 的严格逆映射。 */
    public double nodeLocalXFromParentLocalX(double parentLocalX)
    {
        return anchor.x() + (parentLocalX - position.x() - visualOffset.x() - anchor.x()) / getTotalScaleX();
    }
    /** Function: 父局部坐标 -> 本节点局部坐标(纵向)。 */
    public double nodeLocalYFromParentLocalY(double parentLocalY)
    {
        return anchor.y() + (parentLocalY - position.y() - visualOffset.y() - anchor.y()) / getTotalScaleY();
    }
    /** Function: 本节点局部坐标 -> 父局部坐标, 用于把子节点包围盒换算到父坐标系。 */
    public double parentLocalXFromNodeLocalX(double nodeLocalX)
    {
        return position.x() + visualOffset.x() + anchor.x()
                + (nodeLocalX - anchor.x()) * getTotalScaleX();
    }

    /** Function: 本节点局部坐标 -> 父局部坐标(纵向)。 */
    public double parentLocalYFromNodeLocalY(double nodeLocalY)
    {
        return position.y() + visualOffset.y() + anchor.y()
                + (nodeLocalY - anchor.y()) * getTotalScaleY();
    }

    // ---------------------------------------------------------------- 校验

    private static boolean isFinite(double value)
    {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static boolean isPositive(double value)
    {
        return isFinite(value) && value > 0;
    }
}
