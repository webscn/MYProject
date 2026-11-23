public class MoveTo extends Animation
{
    Easing easing = new Easing(Easing.LINEAR);//缓动为线性缓动
    private Pair targetPosition;
    Pair delta;
    public MoveTo(Node targetNode, int totalFrame, Pair targetPosition)
    {
        super(totalFrame, 0, targetNode);
        this.targetPosition = targetPosition;
    }
    public MoveTo withEasing(Easing easing)
    {
        this.easing = easing;
        return this;
    }
    public void onUpdate()
    {
        targetNode.setPosition(targetPosition.sub(delta.mul(1 - easing.ease(getPercent()))));
    }
    public void onEnd()
    {
        targetNode.setPosition(targetPosition);
        finished = true;
    }
    public void onStart()
    {
        delta = targetPosition.sub(targetNode.getPosition());
    }
    public boolean FinishedCondition()
    {
        return presentFrame >= totalFrame;
    }
}