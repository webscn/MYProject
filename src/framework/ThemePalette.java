package framework;

import java.awt.*;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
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
        Map.entry(36, new Color(0xC9, 0xA8, 0x8C, 76)),
        Map.entry(37, GlassTheme.BLACK),
        Map.entry(38, GlassTheme.FILL),
        Map.entry(39, GlassTheme.FILL_HOVER),
        Map.entry(40, GlassTheme.BORDER),
        Map.entry(41, GlassTheme.TEXT),
        Map.entry(42, GlassTheme.TEXT_MUTED),
        Map.entry(43, GlassTheme.BLUE),
        Map.entry(44, GlassTheme.PURPLE),
        Map.entry(45, GlassTheme.PINK),
        Map.entry(46, GlassTheme.GREEN),
        Map.entry(47, GlassTheme.ORANGE),
        Map.entry(48, GlassTheme.TEXT),
        Map.entry(49, GlassTheme.TEXT_MUTED),
        Map.entry(50, GlassTheme.BORDER_STRONG),
        Map.entry(51, GlassTheme.TEXT_FAINT),
        Map.entry(52, GlassTheme.TEXT),
        Map.entry(53, GlassTheme.FILL_PRESSED),
        Map.entry(58, GlassTheme.BOARD_FILL),
        Map.entry(59, GlassTheme.BOARD_LINE),
        Map.entry(60, GlassTheme.BOARD_RIVER),
        Map.entry(64, GlassTheme.TEXT),
        Map.entry(65, GlassTheme.TEXT),
        Map.entry(66, GlassTheme.TEXT_MUTED),
        Map.entry(67, GlassTheme.TEXT_FAINT),
        Map.entry(68, GlassTheme.BLACK),
        Map.entry(69, GlassTheme.BOARD_RIVER),
        Map.entry(70, GlassTheme.TEXT_MUTED),
        Map.entry(71, new Color(0xFF, 0x6B, 0x6B)),
        Map.entry(72, GlassTheme.PIECE_RED_GLASS),
        Map.entry(73, GlassTheme.PIECE_RED_EDGE),
        Map.entry(74, GlassTheme.PIECE_BLACK_GLASS),
        Map.entry(75, GlassTheme.PIECE_BLACK_EDGE),
        Map.entry(76, GlassTheme.PIECE_RED_TEXT),
        Map.entry(77, GlassTheme.PIECE_BLACK_TEXT),
        Map.entry(78, GlassTheme.HINT_MOVE),
        Map.entry(79, GlassTheme.HINT_CAPTURE),
        Map.entry(80, GlassTheme.INPUT_MASK),
        Map.entry(81, GlassTheme.TEXT),
        Map.entry(82, GlassTheme.TEXT_MUTED),
        Map.entry(83, GlassTheme.TEXT),
        Map.entry(84, GlassTheme.TEXT_MUTED)
    );
    private static Map<Integer,Font> fontMap = Map.ofEntries
    (
        Map.entry(0, ui(Font.PLAIN, 24)),
        Map.entry(4, art(Font.PLAIN, 32)),
        Map.entry(10, art(Font.PLAIN, 32)),
        Map.entry(14, ui(Font.PLAIN, 24)),
        Map.entry(15, ui(Font.PLAIN, 24)),
        Map.entry(16, ui(Font.PLAIN, 24)),
        Map.entry(24, ui(Font.PLAIN, 20)),
        Map.entry(25, ui(Font.PLAIN, 15)),
        Map.entry(26, ui(Font.PLAIN, 16)),
        Map.entry(27, ui(Font.PLAIN, 16)),
        Map.entry(28, ui(Font.BOLD, 34)),
        Map.entry(29, ui(Font.BOLD, 26)),
        Map.entry(30, ui(Font.PLAIN, 15)),
        Map.entry(31, ui(Font.BOLD, 18)),
        Map.entry(64, ui(Font.BOLD, 34)),
        Map.entry(65, ui(Font.BOLD, 22)),
        Map.entry(66, ui(Font.PLAIN, 16)),
        Map.entry(67, ui(Font.PLAIN, 14)),
        Map.entry(68, art(Font.PLAIN, 30)),
        Map.entry(69, art(Font.PLAIN, 32)),
        Map.entry(70, ui(Font.PLAIN, 15)),
        Map.entry(41, ui(Font.PLAIN, 17)),
        Map.entry(42, ui(Font.PLAIN, 16)),
        Map.entry(51, ui(Font.PLAIN, 14)),
        Map.entry(52, ui(Font.BOLD, 19)),
        Map.entry(71, ui(Font.PLAIN, 15)),
        Map.entry(76, art(Font.PLAIN, 30)),
        Map.entry(77, art(Font.PLAIN, 30)),
        Map.entry(81, ui(Font.BOLD, 34)),
        Map.entry(82, ui(Font.PLAIN, 15)),
        Map.entry(83, ui(Font.BOLD, 26)),
        Map.entry(84, ui(Font.PLAIN, 15))
    );
    /** Function: 本机已安装的字体族名(小写), 首次用到字体时才扫一遍。
     *  <p>Linux 上没有 DengXian/KaiTi, 把 Windows 字体名直接交给 Font 会退化成方框, 所以要先查。 */
    private static Set<String> installed;

    private static Set<String> installed()
    {
        if (installed == null)
        {
            Set<String> names = new HashSet<>();
            for (String name : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames())
            {
                names.add(name.toLowerCase());
            }
            installed = names;
        }
        return installed;
    }

    /** Function: 按候选顺序取第一个本机装了的字体; 都没装就退到逻辑字体 SansSerif(Java 保证存在, 且有中文回退)。 */
    private static Font pick(int style, int size, String... candidates)
    {
        Set<String> have = installed();
        for (String name : candidates)
        {
            if (have.contains(name.toLowerCase()))
            {
                return new Font(name, style, size);
            }
        }
        return new Font(Font.SANS_SERIF, style, size);
    }

    /** Function: 正文/UI 字体 —— Windows 是等线, Linux 找思源黑体/文泉驿。 */
    private static Font ui(int style, int size)
    {
        return pick(style, size, "DengXian", "Microsoft YaHei", "Noto Sans CJK SC",
                "Source Han Sans SC", "WenQuanYi Zen Hei", "Droid Sans Fallback");
    }

    /** Function: 标题/棋子用的楷体 —— Linux 上退到思源宋体/文鼎楷书, 尽量保住书法感。 */
    private static Font art(int style, int size)
    {
        return pick(style, size, "KaiTi", "STKaiti", "Noto Serif CJK SC",
                "Source Han Serif SC", "AR PL UKai CN", "AR PL UMing CN");
    }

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
            return ui(Font.PLAIN, 12);
        }
        else
        {
            return font;
        }
    }
}
