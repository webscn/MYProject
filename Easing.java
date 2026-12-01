public class Easing
{
    @FunctionalInterface
    public interface EasingFunction
    {
        double apply(double t);
    }
    private final EasingFunction function;
    public Easing()
    {
        this(LINEAR);
    }
    public Easing(EasingFunction function)
    {
        this.function = function != null ? function : LINEAR;
    }
    public double ease(double t)
    {
        return function.apply(t);
    }
    // 默认方法无缓动
    public static final EasingFunction LINEAR = t -> t;
    // 二次方缓入
    public static final EasingFunction EASE_IN_QUAD = t -> t * t;
    // 二次方缓出
    public static final EasingFunction EASE_OUT_QUAD = t -> t * (2 - t);
    // 三次方缓入
    public static final EasingFunction EASE_IN_CUBIC = t -> t * t * t;
    // 三次方缓出（先减1再计算后加1）
    public static final EasingFunction EASE_OUT_CUBIC = t ->
    {
        double x = t - 1;
        return x * x * x + 1;
    };
    // 四次方缓入 
    public static final EasingFunction EASE_IN_QUART = t -> t * t * t * t;
    // 四次方缓出
    public static final EasingFunction EASE_OUT_QUART = t ->
    {
        double x = t - 1;
        return 1 - x * x * x * x;
    };
    // 五次方缓入
    public static final EasingFunction EASE_IN_QUINT = t -> t * t * t * t * t;
    // 五次方缓出
    public static final EasingFunction EASE_OUT_QUINT = t ->
    {
        double x = t - 1;
        return 1 + x * x * x * x * x;
    };
    // 正弦缓入
    public static final EasingFunction EASE_IN_SINE = t -> 1 - Math.cos(t * Math.PI / 2);
    // 正弦缓出
    public static final EasingFunction EASE_OUT_SINE = t -> Math.sin(t * Math.PI / 2);
    // 正弦缓入缓出: 两端都慢, 中段最快
    public static final EasingFunction EASE_IN_OUT_SINE = t -> -(Math.cos(Math.PI * t) - 1) / 2;
    // 三次方缓入缓出: 起步和收尾都不急停, UI 过渡的默认节奏
    public static final EasingFunction EASE_IN_OUT_CUBIC = t ->
    {
        if (t < 0.5)
        {
            return 4 * t * t * t;
        }
        double x = -2 * t + 2;
        return 1 - x * x * x / 2;
    };
    // 指数缓入（起始缓慢，后急剧加速）
    public static final EasingFunction EASE_IN_EXPO = t -> t == 0 ? 0 : Math.pow(2, 10 * (t - 1));
    // 指数缓出（起始快速，后趋于平缓）
    public static final EasingFunction EASE_OUT_EXPO = t -> t == 1 ? 1 : 1 - Math.pow(2, -10 * t);
    // 弹跳缓出（模拟小球落地反弹效果）
    public static final EasingFunction EASE_OUT_BOUNCE = t ->
    {
        double x = t;
        if (x < 1 / 2.75)
        {
            return 7.5625 * x * x;
        }
        else if (x < 2 / 2.75)
        {
            x -= 1.5 / 2.75;
            return 7.5625 * x * x + 0.75;
        }
        else if (x < 2.5 / 2.75)
        {
            x -= 2.25 / 2.75;
            return 7.5625 * x * x + 0.9375;
        }
        else
        {
            x -= 2.625 / 2.75;
            return 7.5625 * x * x + 0.984375;
        }
    };
    // 回退缓出（先超过终点再回弹至目标值）
    public static final EasingFunction EASE_OUT_BACK = t ->
    {
        double s = 1.70158;
        double x = t - 1;
        return x * x * ((s + 1) * x + s) + 1;
    };
    // 弹性缓出（先过冲再阻尼振荡收敛, 晃动）
    public static final EasingFunction EASE_OUT_ELASTIC = t ->
    {
        if (t == 0)
        {
            return 0;
        }
        if (t == 1)
        {
            return 1;
        }
        double c4 = 2 * Math.PI / 3;
        return Math.pow(2, -10 * t) * Math.sin((t * 10 - 0.75) * c4) + 1;
    };
}