package framework;

/**
 * Function: 全局命名魔法数常量池。
 * 只收录"一眼能看出用途"的魔法数（尺寸、帧数、阈值、强度、偏移等），
 * 跳过固定/无语义的字面量（0、1、2、下标、圆心 0.5、纯数学恒等量）。
 * 均为编译期常量（static final 基本类型，javac 内联），行为不变。
 */
public final class GameConstants
{
    private GameConstants() {}

    // ---- 棋子 ----
    /** 棋子节点直径（像素），同时决定命中区、光晕与文字布局的基准尺寸。 */
    public static final double PIECE_DIAMETER = 52;
    /** 棋子锚点相对格心的横/纵偏移（直径的一半）。 */
    public static final double PIECE_CELL_HALF_OFFSET = PIECE_DIAMETER / 2;
    /** 棋子滑到目标格的动画帧数。 */
    public static final int PIECE_MOVE_ANIMATION_FRAMES = 26;

    // ---- 棋盘 ----
    /** 棋子能被点击命中的最大中心距（像素）。 */
    public static final double BOARD_CELL_HIT_RADIUS = 31;
    /** 棋盘网格线宽（像素）。 */
    public static final float BOARD_GRID_LINE_WIDTH = 1.2f;

    // ---- 落子弹跳动画 ----
    /** 落子弹跳持续帧数。 */
    public static final int PIECE_BOUNCE_DURATION_FRAMES = 18;
    /** 落子弹跳的最大高度（像素）。 */
    public static final double PIECE_BOUNCE_HEIGHT = 10;

    // ---- 走法提示 ----
    /** 可吃子目标的提示圈直径（像素）。 */
    public static final int HINT_CAPTURE_DIAMETER = 30;
    /** 可移动目标的提示圆点直径（像素）。 */
    public static final int HINT_MOVE_DIAMETER = 18;
    /** 吃子提示圈相对外圈的内缩边距（像素）。 */
    public static final int HINT_CAPTURE_INNER_INSET = 6;
    /** 提示逐格递增的出现延迟（帧/格）。 */
    public static final int HINT_PER_CELL_DELAY_FRAMES = 1;
    /** 提示渐显动画的额外时长（帧）。 */
    public static final int HINT_FADE_IN_FRAMES = 4;

    // ---- 棋子点击缩放 ----
    /** 棋子按下时的缩放倍数。 */
    public static final double PIECE_PRESS_SCALE = 0.85;
    /** 棋子悬停时的缩放倍数。 */
    public static final double PIECE_HOVER_SCALE = 1.08;
    /** 棋子按下/释放/移出缩放动画帧数。 */
    public static final int PIECE_PRESS_SCALE_FRAMES = 20;
    /** 棋子悬停缩放动画帧数。 */
    public static final int PIECE_HOVER_SCALE_FRAMES = 10;

    // ---- 吃子动画 ----
    /** 被吃棋子淡出动画帧数。 */
    public static final int CAPTURE_FADE_FRAMES = 5;
    /** 被吃棋子缩小到的倍数。 */
    public static final double CAPTURE_SHRINK_SCALE = 0.40;
    /** 被吃棋子开始移除的延迟（帧）。 */
    public static final int CAPTURE_RETIRE_DELAY_FRAMES = 6;
    /** 被吃棋子爆散的最大半径（像素）。 */
    public static final int CAPTURE_SCATTER_RADIUS = 58;
    /** 被吃棋子爆散的粒子数。 */
    public static final int CAPTURE_SCATTER_COUNT = 32;

    // ---- 场景切换 ----
    /** 场景转场动画的遮罩出场帧数。 */
    public static final int SCENE_TRANSITION_OUT_FRAMES = 12;
    /** 场景转场动画的遮罩入场帧数。 */
    public static final int SCENE_TRANSITION_IN_FRAMES = 14;

    // ---- 棋谱 ----
    /** 棋谱计数滚动文字的字号。 */
    public static final int MOVE_COUNTER_FONT_SIZE = 24;

    // ---- 登录/注册形态切换 ----
    /** 形态切换时隐藏态按钮的缩放倍数（缩小退场）。 */
    public static final double MODE_INACTIVE_SCALE = 0.42;
    /** 注册成功后延迟切场景的帧数。 */
    public static final int REGISTER_SUCCESS_DELAY_FRAMES = 50;
    /** 注册时密码的最短长度。 */
    public static final int MIN_PASSWORD_LENGTH = 4;

    // ---- 存档界面 ----
    /** 右键子按钮弹出动画帧数。 */
    public static final int SAVE_MENU_POP_FRAMES = 10;
    /** 右键子按钮弹出时的起始缩放倍数。 */
    public static final double SAVE_MENU_POP_SCALE = 0.85;
    /** 删除存档后下方行上滑补位的动画帧数。 */
    public static final int SAVE_REFLOW_FRAMES = 14;
}
