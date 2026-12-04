package framework;

import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.Objects;

import framework.widget.ShapeElement;

/**
 * Function: 由节点持有的图形元素推导裁剪区。
 * <p>圆的裁剪区、圆角矩形的圆角, 本质上都是「这一层实际画了什么形状」; 拿元素的 Shape 求交,
 * 就能让裁剪区自动贴合内容, 不必在业务代码里再写一遍几何。
 * <p>元素里没有任何 {@link ShapeElement} 时, 退化为节点尺寸矩形 —— 这对应「纯容器」节点。
 */
public final class ElementClip
{
    private ElementClip() { }

    /**
     * Function: 计算裁剪区。
     *
     * @param elements 节点的图形元素列表, 允许为空
     * @param size     节点的布局尺寸, 元素里没有形状时用它生成矩形裁剪区
     * @return 元素形状的交集; 没有形状元素时返回尺寸矩形
     */
    public static Shape fromElementShapes(List<Element> elements, Vec2 size)
    {
        Objects.requireNonNull(elements, "elements");
        Objects.requireNonNull(size, "size");

        Area intersection = null;
        for (int i = 0; i < elements.size(); i++)
        {
            if (!(elements.get(i) instanceof ShapeElement shapeElement)) continue;
            Area elementArea = new Area(shapeElement.getShape());
            if (intersection == null)
                intersection = elementArea;
            else
                intersection.intersect(elementArea);
        }
        if (intersection != null) return intersection;
        return new Rectangle2D.Double(0, 0, size.x(), size.y());
    }
}
