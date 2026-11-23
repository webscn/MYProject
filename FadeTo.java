public class FadeTo extends Animation
{
    Easing easing = new Easing(Easing.LINEAR);//缓动为线性缓动
    private double targetAlphaRate;
    double delta;
    public FadeTo(Node targetNode, int totalFrame, double targetAlphaRate)
    {
        super(totalFrame, 0, targetNode);
        this.targetAlphaRate = targetAlphaRate;
    }
    public FadeTo withEasing(Easing easing)
    {
        this.easing = easing;
        return this;
    }
    public void onUpdate()
    {
        targetNode.setAlphaRate(targetAlphaRate-delta * (1 - easing.ease ( getPercent())));
    }
    public void onEnd()
    {
        targetNode.setAlphaRate(targetAlphaRate);
        finished = true;
    }
    public void onStart()
    {
        delta = targetAlphaRate - targetNode.getAlphaRate();
    }
    public boolean FinishedCondition()
    {
        return presentFrame >= totalFrame;
    }
}