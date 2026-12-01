public class TextNode extends Node
{
    public TextNode(String text, int paintKey)
    {
        setSize(new Pair(0, 0));
        addElement(new TextElement(new TextShape(text, new Pair(0, 0)), paintKey));
    }
}