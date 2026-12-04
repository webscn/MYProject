package framework;
public record Vec2(double x, double y)
{
    public Vec2 add(Vec2 o)
    {
        return new Vec2(x + o.x(), y + o.y());
    }
    public Vec2 mul(double f)
    {
        return new Vec2(x * f, y * f);
    }
    public Vec2 sub(Vec2 o)
    {
        return new Vec2(x - o.x(), y - o.y());
    }
    @Override public String toString()
    {
        return x + " , " + y;
    }
}
