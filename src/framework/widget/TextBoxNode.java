package framework.widget;

import framework.EasingCurve;
import framework.Focusable;
import framework.GlassTheme;
import framework.KeyInputable;
import framework.Node;
import framework.Vec2;
import framework.ValueTween;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Function: 单行输入框 —— 正文与"正在淡入/淡出的最后一个字"都画在末尾临时 Node 的一条元素上,
 * 整串文本按同一排版绘制, 只把前缀设成全透明, 因此尾字位置由 Java2D 决定, 不会越打越偏。
 *
 * <p>输入流程: 字符进 {@code textNode} → 播透明度动画 → 动画结束把字符并进 {@link #inputText},
 * 再回调 {@link #addInputReaction} 的观察者(此时读 {@link #getInputText} 已是完整字符串)。
 */
public final class TextBoxNode extends Button implements KeyInputable, Focusable
{
    private static final double TEXT_X = 10;
    private static final int FADE_FRAMES = 10;

    private String inputText = "";

    /** 末尾临时 Node: 平时画正文, 输入/退格时只露那一个字。 */
    private final Node textNode = new Node();
    private final TypingTextElement text = new TypingTextElement(GlassTheme.KEY_BODY_TEXT, TEXT_X, 44);
    private final List<Runnable> inputReactions = new ArrayList<>();

    List<Consumer<Character>> enterReaction = new ArrayList<>();

    public TextBoxNode()
    {
        super();
        textNode.setSize(new Vec2(0, 0));
        textNode.setHitTestEnabled(false);
        textNode.addElement(text);
        addChild(textNode);
        showText();
    }

    public void addKeyReaction(Consumer<Character> key)
    {
        enterReaction.add(key);
    }

    /** Function: 正文变化后回调 —— 新字并入正文、或退格删掉一个字时触发。 */
    public void addInputReaction(Runnable reaction)
    {
        inputReactions.add(reaction);
    }

    public void handleKeyTyped(Character key)
    {
        for (Consumer<Character> reaction : enterReaction)
        {
            reaction.accept(key);
        }
    }

    /** Function: 失焦时把还在淡入的那个字立刻并入正文 —— 免得点"确认"时读到半串。 */
    @Override
    public void setFocused(boolean focused)
    {
        super.setFocused(focused);
        if (!focused)
        {
            commitTail();
        }
    }

    /** Function: 当前完整文本 —— 末尾字在动画结束时已并入, 这里拿到的总是全量。 */
    public String getInputText()
    {
        return inputText;
    }

    public void handleKeyInput(Character key)
    {
        if (!Character.isISOControl(key))
        {
            commitTail();
            tail(key, true);
        }
        else if (key == '\b')
        {
            commitTail();
            if (inputText.isEmpty())
            {
                return;
            }
            char gone = inputText.charAt(inputText.length() - 1);
            inputText = inputText.substring(0, inputText.length() - 1);
            tail(gone, false);
            notifyInputChanged();
        }
        else if (key == '\n')
        {
            handleKeyTyped('\n');
        }
    }

    /** Function: 只把末尾那一个字的透明度做动画; fadeIn 为假时是退格残影。动画结束回调里收尾。 */
    private void tail(char character, boolean fadeIn)
    {
        text.setBoxHeight(getSize().y());
        text.setContent(inputText, character);
        double start = fadeIn ? 0 : 1;
        text.setTailAlpha(start);
        ValueTween fade = new ValueTween(() -> text.getTailAlpha(), text::setTailAlpha, fadeIn ? 1 : 0, FADE_FRAMES)
                .by(fadeIn ? EasingCurve.EASE_OUT_QUAD : EasingCurve.EASE_IN_QUAD);
        fade.setOnFinish(fadeIn ? this::commitTail : this::showText);
        textNode.removeAnimationsOfType(ValueTween.class);
        textNode.addAnimation(fade);
    }

    /** Function: 取末尾 Node 上的字, 并入正文, 恢复整串显示, 再叫观察者。 */
    private void commitTail()
    {
        char settled = text.getTailChar();
        if (settled != 0)
        {
            inputText += settled;
            notifyInputChanged();
        }
        showText();
    }

    /** Function: 恢复"整串正文可见"的静止状态。 */
    private void showText()
    {
        textNode.removeAnimationsOfType(ValueTween.class);
        text.setBoxHeight(getSize().y());
        text.setContent(inputText, (char) 0);
    }

    private void notifyInputChanged()
    {
        for (Runnable reaction : inputReactions)
        {
            reaction.run();
        }
    }

    /** Function: 只在 subDirty 为真时重建; 正文由 textNode 画, 这里只挂输入框自身状态。 */
    @Override
    protected void rebuildStateElements()
    {
        if (!subDirty)
        {
            return;
        }
        subNode.clearElements();
        int stateCode = getState().getCode();
        if (stateCode < subElements.length && subElements[stateCode] != null)
        {
            subNode.addElement(subElements[stateCode]);
        }
        subDirty = false;
    }
}
