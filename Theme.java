import java.awt.*;
import java.util.Map;
public class Theme 
{
    private Theme(){}
    private static Map<Integer,Paint> colorMap = Map.of
    (
        0, new Color(1,2,1),
        1, new Color(0,0,255), // blue
        2, new Color(225,0,0), // red
        3, new Color(0, 255, 0) //  green
    );
    private static Map<Integer,Font> fontMap = Map.of
    (

    );
    public static Paint getPaint(int key)
    {
        Paint paint = colorMap.get(key);
        if (paint == null) 
        {
            return new Color(0, 0, 0);
        }
        else
        {
            return paint;
        }
    }
    public static Font getFont(int key)
    {
        Font font = fontMap.get(key);
        if (font == null) 
        {
            return new Font("Arial", Font.PLAIN, 12);
        }
        else
        {
            return font;
        }
    }
}