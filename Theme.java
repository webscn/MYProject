import java.awt.*;
import java.util.Map;
public class Theme 
{
    private Theme(){}
    private static Map<Integer,Paint> colorMap = Map.of
    (
        -1, new Color(255,255,255), // white
        0, new Color(1,2,1),
        1, new Color(0,0,255), // blue
        2, new Color(225,0,0), // red
        3, new Color(0, 255, 0), //  green
        4, new Color(0xFA, 0xF9, 0xF7),      // 棋子字:暖白
        5, new Color(119, 93, 94),           // 红方棋面
        6, new Color(0x3D, 0x4A, 0x5C),      // 黑方棋面
        7, new Color(0x3D, 0x4A, 0x5C, 31)   // 棋子投影(带 alpha)
    );
    private static Map<Integer,Font> fontMap = Map.of
    (
        4, new Font("KaiTi", Font.PLAIN, 32) // 棋子字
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