import java.awt.geom.Ellipse2D;
public final class Ripple extends Animation
{
    // element 挂在底色所在的同一元素列表, 追加在最后才画在底色上面
    private final Node paintNode;
    private final Pair center;
    private final double maxRadius;
    private final Easing easing;
    private final Element rippleElement;
    public Ripple
    (
        Node paintNode,
        Pair center,
        double maxRadius,
        int frames,
        int paintKey,
        Easing.EasingFunction ease
    )
    {
        super(frames + 1, 0, paintNode); // 多留一帧: 让半径恰好长到 maxRadius
        this.paintNode = paintNode;
        this.center = center;
        this.maxRadius = maxRadius;
        this.easing = new Easing(ease);
        this.rippleElement = new Element(new Ellipse2D.Double(center.x(), center.y(), 0, 0), paintKey);
    }
    @Override public void onStart()
    {
        paintNode.addElement(rippleElement);
    }
    @Override public void onUpdate()
    {
        double t = Math.min(1.0, presentFrame / (double) (getTotalFrame() - 1));
        double r = maxRadius * easing.ease(t);
        rippleElement.shape = new Ellipse2D.Double(center.x() - r, center.y() - r, r * 2, r * 2);
    }
    @Override public boolean FinishedCondition() { return presentFrame >= getTotalFrame() - 1; }
    @Override public void onEnd()
    {
        paintNode.removeElement(rippleElement);
        finished = true;
    }
}