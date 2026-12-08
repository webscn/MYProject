package framework.fx;

import framework.Animation;
import framework.Node;
import framework.Vec2;
import framework.widget.TextElement;
import framework.widget.TextLayout;

import java.util.Objects;

/**
 * Function: 打字机 —— 逐字吐出文本, 每吐一个字换一次 TextElement, 播完即停。
 * <p>只保留最后一段子串, 帧间不产生累积对象; 空位不补空格, 依赖宿主左对齐以免整行抖动。
 * Caller: GameScene 结果层、SaveScene 提示行。
 */
public final class Typewriter extends Animation
{
    private static final int FRAME_PER_CHAR = 3;
    private final Node host;
    private final String text;
    private final int paintKey;
    private int shown;

    public Typewriter(Node host, String text, int paintKey)
    {
        this.host = Objects.requireNonNull(host, "host");
        this.text = Objects.requireNonNull(text, "text");
        this.paintKey = paintKey;
        setEndByFrame(Math.max(1, text.length()) * FRAME_PER_CHAR + 1);
        emit(0);
    }

    @Override
    protected void onFrame(int frameIndex)
    {
        int target = Math.min(text.length(), frameIndex / FRAME_PER_CHAR);
        if (target != shown)
            emit(target);
    }

    private void emit(int count)
    {
        shown = count;
        host.clearElements();
        host.addElement(new TextElement(new TextLayout(text.substring(0, count), new Vec2(0, 0), true), paintKey));
    }

    /** Function: 造一个左对齐打字机标签挂到 parent 上, 位置即文字基线中心。 */
    public static Typewriter createLabel(Node parent, String text, int x, int y, int paintKey)
    {
        Node label = new Node();
        label.setSize(new Vec2(0, 0));
        label.setPosition(new Vec2(x, y));
        parent.addChild(label);
        Typewriter writer = new Typewriter(label, text, paintKey);
        label.addAnimation(writer);
        return writer;
    }
}
