import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
/** Function: 固定视口的滚动列表: 行不进命中链, 列表自己当点击目标, 滚轮改内容真值 position
 *  <p>Caller: 场景装配(如 GameSystem.buildSaveScene / buildGameScene) */
public class ListNode extends Node implements Rollable, Clickable
{
    public static final int ROW_HEIGHT = 58;
    private static final long SCROLL_FRAME = 8;
    private final int width;
    private final int rowHeight;
    private final Node contentRoot = new Node();
    private final List<ListRowNode> rows = new ArrayList<>();
    private final List<Consumer<MouseAction>> reactions = new ArrayList<>();
    private double targetOffset = 0;
    private int selectedIndex = -1;
    private IntConsumer onRowClick = index -> {};
    private IntConsumer onRowOpen = index -> {};
    private IntConsumer onRowDelete = index -> {};
    private int menuIndex = -1;

    public ListNode(int width, int visibleRows)
    {
        this(width, ROW_HEIGHT * visibleRows, ROW_HEIGHT);
    }

    public ListNode(int width, int height, int rowHeight)
    {
        this.width = width;
        this.rowHeight = rowHeight;
        setSize(new Pair(width, height));
        setNeedPaintWithClip(true);
        setClip();
        addChildren(contentRoot);
        addReacton(this::onMouse);
    }

    public List<Consumer<MouseAction>> getReactions()
    {
        return reactions;
    }


    private void onMouse(MouseAction action)
    {
        MouseActionType type = action.action();
        if (type != MouseActionType.LPRESS && type != MouseActionType.CLICK && type != MouseActionType.DOUBLE_CLICK
                && type != MouseActionType.RPRESS)
        {
            return;
        }
        int index = indexAt(action.x(), action.y());
        if (index < 0)
        {
            return;
        }
        if (type == MouseActionType.RPRESS)
        {
            openContext(index);
            return;
        }
        if (type == MouseActionType.LPRESS)
        {
            select(index);
        }
        else if (type == MouseActionType.CLICK)
        {
            if (selectedIndex >= 0)
            {
                onRowClick.accept(selectedIndex);
            }
        }
        else if (selectedIndex >= 0)
        {
            onRowOpen.accept(selectedIndex);
        }
    }

    private void openContext(int index)
    {
        if (menuIndex >= 0 && menuIndex < rows.size())
        {
            rows.get(menuIndex).hideContext();
        }
        menuIndex = -1;
        if (index <= 0)
        {
            return;
        }
        select(index);
        menuIndex = index;
        ListRowNode row = rows.get(index);
        row.showContext(() ->
        {
            row.hideContext();
            onRowDelete.accept(index);
        });
    }

    private int indexAt(double x, double y)
    {
        Pair local = new Pair((x - getPosition().x()) / getScale().x(), (y - getPosition().y()) / getScale().y());
        if (local.y() < 0 || local.y() > getSize().y())
        {
            return -1;
        }
        double offset = -contentRoot.getPosition().y();
        int index = (int) Math.floor((local.y() + offset) / rowHeight);
        return index >= 0 && index < rows.size() ? index : -1;
    }

    public void roll(int rotation)
    {
        if (rotation == 0)
        {
            return;
        }
        scrollTo(targetOffset + rotation * (rowHeight / 2.0));
    }

    public void scrollTo(double offset)
    {
        targetOffset = Math.max(0, Math.min(offset, maxOffset()));
        contentRoot.removeAnimation(PairTween.class);
        contentRoot.addAnimation(new PairTween(contentRoot::getPosition, contentRoot::setPosition,
                new Pair(0, -targetOffset), SCROLL_FRAME).by(Easing.EASE_OUT_CUBIC));
    }

    private double maxOffset()
    {
        return Math.max(0, rows.size() * rowHeight - getSize().y());
    }

    public ListRowNode addRow(String title, String subInfo)
    {
        return addRow(title, subInfo, 24);
    }

    public ListRowNode addRow(String title, String subInfo, int titleKey)
    {
        ListRowNode row = new ListRowNode(width, rowHeight, title, subInfo, titleKey);
        row.setPosition(new Pair(0, rows.size() * rowHeight));
        rows.add(row);
        contentRoot.addChildren(row);
        return row;
    }

    public Node clearRows()
    {
        contentRoot.clearChildren();
        rows.clear();
        selectedIndex = -1;
        menuIndex = -1;
        targetOffset = 0;
        contentRoot.setPosition(new Pair(0, 0));
        contentRoot.removeAnimation(PairTween.class);
        return this;
    }

    public void select(int index)
    {
        if (index < 0 || index >= rows.size() || index == selectedIndex)
        {
            return;
        }
        selectedIndex = index;
        Router.getInstance().setFocused(rows.get(index));
        ensureVisible(index);
    }

    public void ensureVisible(int index)
    {
        double top = index * rowHeight;
        double viewHeight = getSize().y();
        if (top < targetOffset)
        {
            scrollTo(top);
        }
        else if (top + rowHeight > targetOffset + viewHeight)
        {
            scrollTo(top + rowHeight - viewHeight);
        }
    }

    public int getSelectedIndex()
    {
        return selectedIndex;
    }

    public void setOnRowClick(IntConsumer onRowClick)
    {
        this.onRowClick = onRowClick;
    }

    public void setOnRowOpen(IntConsumer onRowOpen)
    {
        this.onRowOpen = onRowOpen;
    }

    public void setOnRowDelete(IntConsumer onRowDelete)
    {
        this.onRowDelete = onRowDelete;
    }
}
