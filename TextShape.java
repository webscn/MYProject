public record TextShape(String text, Pair position, boolean leftAlign)
{
    public TextShape(String text, Pair position)
    {
        this(text, position, false);
    }
    public String toString()
    {
        return text;
    }
}
