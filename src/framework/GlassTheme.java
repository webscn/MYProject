package framework;

import java.awt.Color;

/**
 * Function: 玻璃拟态配色 —— 纯黑底 + 低透明度白玻璃 + 亮边 + 五个强调色。
 * 与 {@link ThemePalette} 的暖木色系并存: 棋盘/棋子继续用暖色以保证可读, 界面外壳换成这一套。
 * 这里的 key 已经登记进 ThemePalette, 绘图层直接用 getPaint(key) / getFont(key) 取。
 */
public final class GlassTheme
{
    private GlassTheme()
    {
    }

    public static final Color BLACK = new Color(0x00, 0x00, 0x00);
    public static final Color FILL = new Color(255, 255, 255, 30);
    public static final Color FILL_HOVER = new Color(255, 255, 255, 46);
    public static final Color FILL_PRESSED = new Color(255, 255, 255, 18);
    public static final Color BORDER = new Color(255, 255, 255, 64);
    public static final Color BORDER_STRONG = new Color(255, 255, 255, 96);
    public static final Color TEXT = new Color(0xF5, 0xF5, 0xF7);
    public static final Color TEXT_MUTED = new Color(255, 255, 255, 140);
    public static final Color TEXT_FAINT = new Color(255, 255, 255, 92);

    public static final Color BLUE = new Color(0x29, 0x97, 0xFF);
    public static final Color PURPLE = new Color(0xBF, 0x5A, 0xF2);
    public static final Color PINK = new Color(0xFF, 0x37, 0x5F);
    public static final Color GREEN = new Color(0x30, 0xD1, 0x58);
    public static final Color ORANGE = new Color(0xFF, 0x9F, 0x0A);

    public static final int KEY_BLACK = 37;
    public static final int KEY_FILL = 38;
    public static final int KEY_FILL_HOVER = 39;
    public static final int KEY_BORDER = 40;
    public static final int KEY_TEXT = 41;
    public static final int KEY_TEXT_MUTED = 42;
    public static final int KEY_BLUE = 43;
    public static final int KEY_PURPLE = 44;
    public static final int KEY_PINK = 45;
    public static final int KEY_GREEN = 46;
    public static final int KEY_ORANGE = 47;
    public static final int KEY_TITLE = 48;
    public static final int KEY_LABEL = 49;
    public static final int KEY_CAPTION = 51;
    public static final int KEY_BUTTON_TEXT = 52;
    public static final int KEY_FILL_PRESSED = 53;
    public static final int KEY_ACCENT_GRADIENT = 54;
    public static final int KEY_ACCENT_GRADIENT_HOVER = 55;
    public static final int KEY_ACCENT_GRADIENT_PRESSED = 56;
    public static final int KEY_GLASS_EDGE = 57;

    /** Function: 棋盘面与网格线 —— 暗玻璃盘面, 网格线取亮色, 避免整屏一块白。 */
    public static final int KEY_BOARD = 58;
    public static final int KEY_BOARD_LINE = 59;
    public static final int KEY_BOARD_RIVER = 60;

    public static final Color BOARD_FILL = new Color(255, 255, 255, 16);
    public static final Color BOARD_LINE = new Color(255, 255, 255, 62);
    public static final Color BOARD_RIVER = new Color(255, 255, 255, 118);

    /** Function: 棋子玻璃盘 —— 红方暖红, 黑方冷蓝, 中间留白玻璃底以便 KaiTi 白字可读。 */
    public static final int KEY_PIECE_RED_GLASS = 72;
    public static final int KEY_PIECE_RED_EDGE = 73;
    public static final int KEY_PIECE_BLACK_GLASS = 74;
    public static final int KEY_PIECE_BLACK_EDGE = 75;
    public static final Color PIECE_RED_GLASS = new Color(0xFF, 0x4D, 0x4D, 66);
    public static final Color PIECE_RED_EDGE = new Color(0xFF, 0x6B, 0x6B, 170);
    public static final Color PIECE_BLACK_GLASS = new Color(0x6E, 0x9E, 0xFF, 58);
    public static final Color PIECE_BLACK_EDGE = new Color(0x8F, 0xB6, 0xFF, 160);

    /** Function: 棋子文字的配色键 —— 同一个 key 同时提供 KaiTi 字形与颜色。 */
    public static final int KEY_PIECE_RED_TEXT = 76;
    public static final int KEY_PIECE_BLACK_TEXT = 77;
    public static final Color PIECE_RED_TEXT = new Color(0xFF, 0x9A, 0x9A);
    public static final Color PIECE_BLACK_TEXT = new Color(0xB9, 0xCF, 0xFF);

    /** Function: 可走提示 —— 空格淡蓝点, 可吃淡红环。 */
    public static final int KEY_HINT_MOVE = 78;
    public static final int KEY_HINT_CAPTURE = 79;
    public static final Color HINT_MOVE = new Color(0x29, 0x97, 0xFF, 150);
    public static final Color HINT_CAPTURE = new Color(0xFF, 0x37, 0x5F, 170);

    /** Function: 输入框溢出文字的遮罩色 —— 近似"黑底 + 白玻璃"的合成结果, 只是个深色渐变。 */
    public static final int KEY_INPUT_MASK = 80;
    public static final Color INPUT_MASK = new Color(0x12, 0x12, 0x18, 238);

    /** Function: 标题与说明文字的配色键 —— 旧 key 28/29/26/30 的颜色是半透明苔绿与暗红, 压在纯黑上几乎看不见, 故另起一套。 */
    public static final int KEY_HERO_TEXT = 81;
    public static final int KEY_HERO_SUB_TEXT = 82;
    public static final int KEY_SECTION_TITLE = 83;
    public static final int KEY_FIELD_LABEL = 84;

    /** Function: 玻璃文字键 —— TextElement 用同一个 key 取颜色和字体, 所以每套字号都要配一个独立 key。 */
    public static final int KEY_TITLE_TEXT = 64;
    public static final int KEY_SECTION_TEXT = 65;
    public static final int KEY_BODY_TEXT = 66;
    public static final int KEY_CAPTION_TEXT = 67;
    public static final int KEY_PIECE_TEXT = 68;
    public static final int KEY_RIVER_TEXT = 69;
    public static final int KEY_MOVE_ROW_TEXT = 70;

    /** Function: 卡片的玻璃半径 —— 外层 32, 内层 20, 与网页的 r-outer/r-inner 对应。 */
    public static final int RADIUS_OUTER = 32;
    public static final int RADIUS_INNER = 20;
    public static final int RADIUS_PILL = 999;
}
