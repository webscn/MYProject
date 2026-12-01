import java.awt.*;
import java.util.Map;
public class Theme 
{
    private Theme(){}
    //--------------------------------北欧极简调色板--------------------------------
    // 规矩: 饱和度全压在 30% 以下, 深色只用一个炭灰, 亮色只用一个暖白, 分区靠沙色描边而不是阴影
    public static final Color CHARCOAL = new Color(0x3D, 0x3D, 0x3D);   // 标题与主按钮底: 深而不黑
    public static final Color WARM_WHITE = new Color(0xF5, 0xF0, 0xEB); // 页面画布: 带木质暖调
    public static final Color WOOD = new Color(0xA8, 0x92, 0x79);       // 次级文字与装饰: 浅橡木
    public static final Color MOSS = new Color(0x5A, 0x7A, 0x6B);       // hover 与成功态: 室内植物的绿
    public static final Color GREY_BLUE = new Color(0x7B, 0xA0, 0xB8);  // 需要后退的冷色信息
    public static final Color SAND = new Color(0xC9, 0xA8, 0x8C);       // 分隔线与图块底
    private static final Color CHARCOAL_DARK = new Color(0x2E, 0x2E, 0x2E); // 按下只压暗一档, 不位移
    private static Map<Integer,Paint> colorMap = Map.ofEntries
    (
        Map.entry(-1, new Color(255,255,255)),         // 熄灯哨兵: paintSelf 见到 -1 直接 return, 不落墨
        Map.entry(0, CHARCOAL),                        // 默认前景: 描边/文字/禁用
        Map.entry(1, CHARCOAL),                        // 按钮常态: 炭灰填充
        Map.entry(2, MOSS),                            // 按钮悬停: 转苔绿, 只改色不改形
        Map.entry(3, CHARCOAL_DARK),                   // 按钮按下: 再压暗一档
        Map.entry(4, new Color(0xFA, 0xF9, 0xF7)),     // 棋子字: 暖白(原配色保留)
        Map.entry(5, new Color(119, 93, 94)),          // 红方棋面(原配色保留)
        Map.entry(6, new Color(0x3D, 0x4A, 0x5C)),     // 黑方棋面(原配色保留)
        Map.entry(7, new Color(0x3D, 0x4A, 0x5C, 31)), // 棋子影(原配色保留)
        Map.entry(8, new Color(95, 74, 75)),           // 红方棋面聚焦(原配色保留)
        Map.entry(9, new Color(46, 56, 69)),           // 黑方棋面聚焦(原配色保留)
        Map.entry(10, WOOD),                           // 河界字与次级标题: 木色
        Map.entry(11, new Color(0x6E, 0x5F, 0x52, 118)), // 提示点(空格): 淡墨褐(原配色保留)
        Map.entry(12, new Color(0xB0, 0x37, 0x2E, 200)), // 吃子环: 朱砂(原配色保留)
        Map.entry(13, WARM_WHITE),                     // 桌面底衬: 页面画布
        Map.entry(14, CHARCOAL),                       // ↓ 调色板直取: 新代码优先用这些
        Map.entry(15, WARM_WHITE),                     // 暖白: 深底上的文字
        Map.entry(16, WOOD),                           // 木色
        Map.entry(17, MOSS),                           // 苔绿
        Map.entry(18, GREY_BLUE),                      // 灰蓝
        Map.entry(19, SAND),                           // 沙色
        Map.entry(20, SAND),                           // 棋盘线: 常态被 LineElement 压到 0.16, 鼠标附近才实
        Map.entry(21, new Color(255, 255, 255, 153)),  // 软白卡面(语义 key, 值同 4)
        Map.entry(22, new Color(255, 255, 255, 235)),  // 输入框底: 比卡片再实一点, 读得出是"可填"
        Map.entry(23, new Color(0x5A, 0x7A, 0x6B, 38)) // 输入框聚焦: 苔绿薄雾, 替代外环
    );
    private static Map<Integer,Font> fontMap = Map.ofEntries
    (
        Map.entry(0, new Font("DengXian", Font.PLAIN, 24)),  // 输入框文字: 等线, 无衬线才配得上极简面
        Map.entry(4, new Font("KaiTi", Font.PLAIN, 32)),  // 棋子字: 汉字棋子留楷体, 与界面字分开
        Map.entry(10, new Font("KaiTi", Font.PLAIN, 32)), // 河界字: 棋盘装饰, 留楷体
        Map.entry(14, new Font("DengXian", Font.PLAIN, 24)), // 标题字色(炭灰)
        Map.entry(15, new Font("DengXian", Font.PLAIN, 24)), // 按钮叠字/暖白
        Map.entry(16, new Font("DengXian", Font.PLAIN, 24))  // 木色标题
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
