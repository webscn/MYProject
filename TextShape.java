public record TextShape(String text, Pair position, boolean leftAlign)
{
    public TextShape(String text, Pair position) // 默认居中: 老调用点一个都不用改
    {
        this(text, position, false);
    }
    public String toString()
    {
        return text;
    }
}
