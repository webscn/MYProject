package framework;

import java.awt.*;
import java.util.Map;
public class ThemePalette
{
    private ThemePalette(){}

    public static final Color CHARCOAL = new Color(0x3D, 0x3D, 0x3D);
    public static final Color WARM_WHITE = new Color(0xF5, 0xF0, 0xEB);
    public static final Color WOOD = new Color(0xA8, 0x92, 0x79);
    public static final Color MOSS = new Color(0x5A, 0x7A, 0x6B);
    public static final Color GREY_BLUE = new Color(0x7B, 0xA0, 0xB8);
    public static final Color SAND = new Color(0xC9, 0xA8, 0x8C);
    private static final Color CHARCOAL_DARK = new Color(0x2E, 0x2E, 0x2E);
    private static Map<Integer,Paint> colorMap = Map.ofEntries
    (
        Map.entry(-1, new Color(255,255,255)),
        Map.entry(0, CHARCOAL),
        Map.entry(1, CHARCOAL),
        Map.entry(2, MOSS),
        Map.entry(3, CHARCOAL_DARK),
        Map.entry(4, new Color(0xFA, 0xF9, 0xF7)),
        Map.entry(5, new Color(119, 93, 94)),
        Map.entry(6, new Color(0x3D, 0x4A, 0x5C)),
        Map.entry(7, new Color(0x3D, 0x4A, 0x5C, 31)),
        Map.entry(8, new Color(95, 74, 75)),
        Map.entry(9, new Color(46, 56, 69)),
        Map.entry(10, WOOD),
        Map.entry(11, new Color(0x6E, 0x5F, 0x52, 118)),
        Map.entry(12, new Color(0xB0, 0x37, 0x2E, 200)),
        Map.entry(13, WARM_WHITE),
        Map.entry(14, CHARCOAL),
        Map.entry(15, WARM_WHITE),
        Map.entry(16, WOOD),
        Map.entry(17, MOSS),
        Map.entry(18, GREY_BLUE),
        Map.entry(19, SAND),
        Map.entry(20, SAND),
        Map.entry(21, new Color(255, 255, 255, 153)),
        Map.entry(22, new Color(255, 255, 255, 235)),
        Map.entry(23, new Color(0x5A, 0x7A, 0x6B, 38)),
        Map.entry(24, CHARCOAL),
        Map.entry(25, new Color(0x8C, 0x86, 0x7E)),
        Map.entry(28, new Color(0x5A, 0x7A, 0x6B, 38)),
        Map.entry(29, new Color(0x5A, 0x7A, 0x6B, 70)),
        Map.entry(26, new Color(0xA8, 0x3B, 0x32)),
        Map.entry(27, CHARCOAL_DARK),
        Map.entry(30, new Color(0xBE, 0x4B, 0x41)),
        Map.entry(31, new Color(0x8C, 0x2F, 0x28)),
        Map.entry(32, new Color(0x8E, 0xB2, 0xC9)),
        Map.entry(33, new Color(0x5E, 0x81, 0x99)),
        Map.entry(34, new Color(0x8A, 0x6E, 0x6F)),
        Map.entry(35, new Color(0x4C, 0x5A, 0x6E)),
        Map.entry(36, new Color(0xC9, 0xA8, 0x8C, 76))
    );
    private static Map<Integer,Font> fontMap = Map.ofEntries
    (
        Map.entry(0, new Font("DengXian", Font.PLAIN, 24)),
        Map.entry(4, new Font("KaiTi", Font.PLAIN, 32)),
        Map.entry(10, new Font("KaiTi", Font.PLAIN, 32)),
        Map.entry(14, new Font("DengXian", Font.PLAIN, 24)),
        Map.entry(15, new Font("DengXian", Font.PLAIN, 24)),
        Map.entry(16, new Font("DengXian", Font.PLAIN, 24)),
        Map.entry(24, new Font("DengXian", Font.PLAIN, 20)),
        Map.entry(25, new Font("DengXian", Font.PLAIN, 15)),
        Map.entry(26, new Font("DengXian", Font.PLAIN, 16)),
        Map.entry(27, new Font("DengXian", Font.PLAIN, 16))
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
