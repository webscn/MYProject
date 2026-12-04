package framework.widget;

import framework.Vec2;
public record TextLayout(String text, Vec2 position, boolean leftAlign)
{
    public TextLayout(String text, Vec2 position)
    {
        this(text, position, false);
    }
}
