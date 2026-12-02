public record Pair(double x, double y)
{
    public Pair add(Pair o)
    {
        return new Pair(x + o.x(), y + o.y());
    }
    public Pair mul(double f)
    {
        return new Pair(x * f, y * f);
    }
    public Pair sub(Pair o)
    {
        return new Pair(x - o.x(), y - o.y());
    }
    public Pair Max(Pair o)
    {
        double x = Math.max(this.x(), o.x()), y = Math.max(this.y(), o.y());
        return new Pair(x, y);
    }
    public Pair Min(Pair o)
    {
        double x = Math.min(this.x(), o.x()), y = Math.min(this.y(), o.y());
        return new Pair(x, y);
    }
    @Override public String toString()
    {
        return x + " , " + y;
    }
}
