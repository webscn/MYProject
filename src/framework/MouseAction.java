package framework;

/**
 * Function: 一次鼠标/滚轮动作 —— 动作类型、发生时的世界坐标、被点节点自己的局部坐标、滚轮量。
 * <p>为什么两个坐标都要: 世界坐标适合"换算成本节点坐标后做几何判断"(如棋盘);
 * 局部坐标适合"我已经是那个滚动视口了, 我只要知道点在我内部的哪里"。只给世界坐标的话,
 * 内容层就得自己减掉全部祖先偏移, 祖先一挪位置点到行号就错。
 * <p>没有具体目标节点的动作(EXIT、滚动), 局部坐标与世界坐标相同。
 */
public record MouseAction(MouseActionType action, Vec2 worldPoint, Vec2 localPoint, int amount)
{
    /** Function: 只有位置没有滚轮量的事件(局部坐标 = 世界坐标), 语法糖。 */
    public MouseAction(MouseActionType action, Vec2 worldPoint)
    {
        this(action, worldPoint, worldPoint, 0);
    }

    /** Function: 只有位置和滚轮量的事件(局部坐标 = 世界坐标), 语法糖。 */
    public MouseAction(MouseActionType action, Vec2 worldPoint, int amount)
    {
        this(action, worldPoint, worldPoint, amount);
    }

    /** Function: 位置 + 目标节点局部坐标, 无滚轮量。 */
    public MouseAction(MouseActionType action, Vec2 worldPoint, Vec2 localPoint)
    {
        this(action, worldPoint, localPoint, 0);
    }

    /** Function: 世界坐标 X。 */
    public double x() { return worldPoint.x(); }

    /** Function: 世界坐标 Y。 */
    public double y() { return worldPoint.y(); }

    /** Function: 目标节点局部坐标 X。 */
    public double localX() { return localPoint.x(); }

    /** Function: 目标节点局部坐标 Y。 */
    public double localY() { return localPoint.y(); }
}
