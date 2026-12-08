package framework;

import framework.widget.ButtonState;
import framework.widget.ControlState;
import framework.widget.ShapeElement;

import java.awt.Rectangle;

/**
 * Function: 列表行 —— 管理选中/悬停的视觉状态, 不参与命中(命中由父列表视口路由)。
 * <p>职责边界: 持有 {@link ControlState} 作为唯一事实, 底色由状态派生, 与 {@code Button} 同范式;
 * 行内容(文字/按钮等)由调用方作为子节点挂进来, 本类不认业务。
 * <p>选中态的唯一来源是全局焦点({@link InputRouter#setFocused(Focusable)});
 * 悬停由列表父节点通过 {@link #setHoveredState} 写入。
 */
public class ListRowNode extends Node implements Focusable
{
    private final ControlState control = new ControlState();
    private final int width;
    private final int height;
    private boolean dirty = true;

    public ListRowNode(int width, int height)
    {
        this.width = width;
        this.height = height;
        setSize(new Vec2(width, height));
    }

    /** Function: 列表父节点在路由鼠标动作时写入悬停位。 */
    public void setHoveredState(boolean hovered)
    {
        if (control.setHovered(hovered))
        {
            dirty = true;
        }
    }

    @Override
    public void setFocused(boolean focused)
    {
        if (control.setFocused(focused))
        {
            dirty = true;
        }
    }

    @Override
    public void update()
    {
        if (dirty)
        {
            rebuildBackground();
            dirty = false;
        }
        super.update();
    }

    private void rebuildBackground()
    {
        clearElements();
        ButtonState state = control.derive();
        if (state == ButtonState.FOCUSED)
        {
            addElement(new ShapeElement(new Rectangle(0, 0, width, height), GlassTheme.KEY_FILL_HOVER));
        }
        else if (state == ButtonState.HOVERED)
        {
            addElement(new ShapeElement(new Rectangle(0, 0, width, height), GlassTheme.KEY_FILL));
        }
    }
}
