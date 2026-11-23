public record MouseAction(MouseActionType action, Pair position) 
{ 
    public double x(){return position.x();}
    public double y(){return position.y();}
}