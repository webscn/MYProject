public record MouseAction(MouseActionType action, Pair position, int amount)
{
    public MouseAction(MouseActionType action, Pair position)
    {
        this(action, position, 0);
    }
    public double x(){return position.x();}
    public double y(){return position.y();}
}
