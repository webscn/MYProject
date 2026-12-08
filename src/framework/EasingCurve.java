package framework;
public class EasingCurve
{
    @FunctionalInterface
    public interface Curve
    {
        double apply(double t);
    }
    private final Curve function;
    public EasingCurve()
    {
        this(LINEAR);
    }
    public EasingCurve(Curve function)
    {
        this.function = function != null ? function : LINEAR;
    }
    public double apply(double t)
    {
        return function.apply(t);
    }

    public static final Curve LINEAR = t -> t;

    public static final Curve EASE_IN_QUAD = t -> t * t;

    public static final Curve EASE_OUT_QUAD = t -> t * (2 - t);

    public static final Curve EASE_IN_CUBIC = t -> t * t * t;

    public static final Curve EASE_OUT_CUBIC = t ->
    {
        double x = t - 1;
        return x * x * x + 1;
    };

    public static final Curve EASE_IN_QUART = t -> t * t * t * t;

    public static final Curve EASE_OUT_QUART = t ->
    {
        double x = t - 1;
        return 1 - x * x * x * x;
    };

    public static final Curve EASE_IN_QUINT = t -> t * t * t * t * t;

    public static final Curve EASE_OUT_QUINT = t ->
    {
        double x = t - 1;
        return 1 + x * x * x * x * x;
    };

    public static final Curve EASE_IN_SINE = t -> 1 - Math.cos(t * Math.PI / 2);

    public static final Curve EASE_OUT_SINE = t -> Math.sin(t * Math.PI / 2);

    public static final Curve EASE_IN_OUT_SINE = t -> -(Math.cos(Math.PI * t) - 1) / 2;

    public static final Curve EASE_IN_OUT_CUBIC = t ->
    {
        if (t < 0.5)
        {
            return 4 * t * t * t;
        }
        double x = -2 * t + 2;
        return 1 - x * x * x / 2;
    };

    public static final Curve EASE_IN_EXPO = t -> t == 0 ? 0 : Math.pow(2, 10 * (t - 1));

    public static final Curve EASE_OUT_EXPO = t -> t == 1 ? 1 : 1 - Math.pow(2, -10 * t);

    public static final Curve EASE_OUT_BOUNCE = t ->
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

    public static final Curve EASE_OUT_BACK = t ->
    {
        double s = 1.70158;
        double x = t - 1;
        return x * x * ((s + 1) * x + s) + 1;
    };

    public static final Curve EASE_OUT_ELASTIC = t ->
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

    /**
     * Function: 欠阻尼弹簧 —— 先冲过目标 15%, 回摆到 -4%, 再轻弹到 +3.5%, 最后收敛。
     * 四段轨迹在衔接处速度归零, 因此没有折角; 首尾严格为 0 与 1, 不会残留位移。
     * 与 EASE_OUT_ELASTIC 的区别: 只有两次可见振荡, 幅度够但不晃, 适合棋子落格这种"砸一下"的场合。
     */
    public static final Curve EASE_OUT_SPRING = t -> springStep(t, 1.15, 0.96, 1.035);

    /** Function: 欠阻尼弹簧的轻量版 —— 冲过 4.5%, 回摆 1%, 再弹 0.8%, 适合小位移或次要元素。 */
    public static final Curve EASE_OUT_SPRING_SOFT = t -> springStep(t, 1.045, 0.990, 1.008);

    /**
     * Function: 连续阻尼弹簧 —— 单次过冲约 6.8%, 随后轻回落收敛, 全程速度连续。
     * 解析式: y(t) = 1 - e^(-z*w*t) * (cos(wd*t) + z/sqrt(1-z^2) * sin(wd*t)), wd = w*sqrt(1-z^2)。
     * 和 EASE_OUT_SPRING 的分段轨迹相比没有"每段速度归零"的接缝, 落到格子上不会一发一顿。
     */
    public static final Curve EASE_OUT_DAMPED = t -> dampedSpring(t, 0.65, 10.0);

    private static final double SPRING_PEAK_AT = 0.42;
    private static final double SPRING_DIP_AT = 0.70;
    private static final double SPRING_BUMP_AT = 0.88;

    /**
     * Function: 把弹簧轨迹拆成"冲顶 -> 回摆 -> 二次弹起 -> 收敛"四段, 逐段平滑衔接。
     * 首段用二次减速保证起手够快(不会像纯弹簧那样从静止慢慢加速), 后三段用 smoothstep 让速度在关键帧归零。
     */
    private static double springStep(double t, double peak, double dip, double bump)
    {
        if (t <= 0)
        {
            return 0;
        }
        if (t >= 1)
        {
            return 1;
        }
        if (t < SPRING_PEAK_AT)
        {
            return peak * EASE_OUT_QUAD.apply(t / SPRING_PEAK_AT);
        }
        if (t < SPRING_DIP_AT)
        {
            return lerp(peak, dip, smoothStep((t - SPRING_PEAK_AT) / (SPRING_DIP_AT - SPRING_PEAK_AT)));
        }
        if (t < SPRING_BUMP_AT)
        {
            return lerp(dip, bump, smoothStep((t - SPRING_DIP_AT) / (SPRING_BUMP_AT - SPRING_DIP_AT)));
        }
        return lerp(bump, 1, smoothStep((t - SPRING_BUMP_AT) / (1 - SPRING_BUMP_AT)));
    }

    /**
     * Function: 二阶欠阻尼系统的阶跃响应。
     * @param zeta 阻尼比, 越小过冲越大
     * @param omega 无阻尼角频率, 越大越快到位
     */
    private static double dampedSpring(double t, double zeta, double omega)
    {
        if (t <= 0)
        {
            return 0;
        }
        if (t >= 1)
        {
            return 1;
        }
        double wd = omega * Math.sqrt(1 - zeta * zeta);
        return 1 - Math.exp(-zeta * omega * t)
                * (Math.cos(wd * t) + (zeta * omega / wd) * Math.sin(wd * t));
    }

    /** Function: 三次平滑阶跃, 首尾速度为 0, 用来消除关键帧处的折角。 */
    private static double smoothStep(double x)
    {
        double c = Math.max(0, Math.min(1, x));
        return c * c * (3 - 2 * c);
    }

    private static double lerp(double from, double to, double k)
    {
        return from + (to - from) * k;
    }
}
