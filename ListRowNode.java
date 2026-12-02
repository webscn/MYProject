import java.awt.Rectangle;
/** Function: 列表的一行: 大字标题 + 小字副信息(可空), 自身只做 Focusable(选中靠 ListNode 派)
 *  <p>Caller: ListNode.addRow */
public class ListRowNode extends Node implements Focusable
{
    private final Node subNode = new Node();
    private final ShapeElement[] subElements = new ShapeElement[10];
    private final Node titleNode = new Node();
    private final Node subInfoNode = new Node();
    private final int titleKey;
    private final Button deleteBtn;
    private final Button cancelBtn;
    private Runnable deleteAction = () -> {};
    private ButtonState state = ButtonState.NORMAL;
    private boolean subDirty = true;
    private String title;
    private String subInfo;

    public ListRowNode(int width, int height, String title, String subInfo)
    {
        this(width, height, title, subInfo, 24);
    }

    public ListRowNode(int width, int height, String title, String subInfo, int titleKey)
    {
        this.title = title;
        this.subInfo = subInfo == null ? "" : subInfo;
        this.titleKey = titleKey;
        setSize(new Pair(width, height));
        subElements[ButtonState.HOVERED.getCode()] = new ShapeElement(new Rectangle(0, 0, width, height), 28);
        subElements[ButtonState.FOCUSED.getCode()] = new ShapeElement(new Rectangle(0, 0, width, height), 29);
        addChildren(subNode);
        boolean hasSub = !this.subInfo.isEmpty();
        titleNode.setSize(new Pair(0, 0));
        titleNode.setPosition(new Pair(18, hasSub ? 21 : height / 2.0));
        subInfoNode.setSize(new Pair(0, 0));
        subInfoNode.setPosition(new Pair(18, 42));
        addChildren(titleNode);
        if (hasSub)
        {
            addChildren(subInfoNode);
        }
        refreshText();
        deleteBtn = Ui.button(this, "删 除", 0, 0, width / 2, height, true, false, 5, 8, 34, 15, () ->
        {
            hideContext();
            deleteAction.run();
        });
        cancelBtn = Ui.button(this, "取 消", width / 2, 0, width - width / 2, height, false, true, 6, 9, 35, 15, this::hideContext);
        deleteBtn.setExist(false);
        cancelBtn.setExist(false);
    }

    public void showContext(Runnable deleteAction)
    {
        this.deleteAction = deleteAction;
        deleteBtn.removeAnimation(Tween.class);
        deleteBtn.setVisualAlphaMul(1);
        cancelBtn.removeAnimation(Tween.class);
        cancelBtn.setVisualAlphaMul(1);
        deleteBtn.setExist(true);
        cancelBtn.setExist(true);
    }

    public void hideContext()
    {
        deleteBtn.setExist(false);
        cancelBtn.setExist(false);
    }

    public boolean isContextShown()
    {
        return deleteBtn.getExist();
    }

    @Override public void update()
    {
        updateSubNode();
        super.update();
    }

    private void updateSubNode()
    {
        if (!subDirty)
        {
            return;
        }
        subNode.clearElement();
        ShapeElement element = subElements[state.getCode()];
        if (element != null)
        {
            subNode.addElement(element);
        }
        subDirty = false;
    }

    public void setState(ButtonState newState)
    {
        if (state == newState)
        {
            return;
        }
        state = newState;
        subDirty = true;
    }

    public ButtonState getState()
    {
        return state;
    }

    public void setTitle(String title)
    {
        this.title = title;
        refreshText();
    }

    public void setSubInfo(String subInfo)
    {
        this.subInfo = subInfo == null ? "" : subInfo;
        refreshText();
    }

    public String getTitle()
    {
        return title;
    }

    private void refreshText()
    {
        titleNode.clearElement();
        titleNode.addElement(new TextElement(new TextShape(title, new Pair(0, 0), true), titleKey));
        if (!subInfo.isEmpty())
        {
            subInfoNode.clearElement();
            subInfoNode.addElement(new TextElement(new TextShape(subInfo, new Pair(0, 0), true), 25));
        }
    }
}
