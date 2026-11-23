public final class Pop extends Animation
{
    private final Pair from;
    private final Pair to;
    private final Easing easing;
    public Pop(Node targetNode, int frames, Pair from, Pair to, Easing.EasingFunction ease)
    {
        super(frames + 1, 0, targetNode); // 多留一帧: 让 t 恰好走到 1.0
        this.from = from;
        this.to = to;
        this.easing = new Easing(ease);
    }
    public Pop(Node targetNode, int frames, double fromScale)
    {
        this(targetNode, frames, new Pair(fromScale, fromScale), new Pair(1, 1), Easing.EASE_OUT_BACK);
    }
    @Override public void onStart() { }
    @Override public void onUpdate()
    {
        double t = Math.min(1.0, presentFrame / (double) (getTotalFrame() - 1));
        double e = easing.ease(t);
        // OUT_BACK 收缩过冲会探到负数, setScale 守卫拒收会导致冻结, 钳在 0.001 上
        double sx = Math.max(0.001, from.x() + (to.x() - from.x()) * e);
        double sy = Math.max(0.001, from.y() + (to.y() - from.y()) * e);
        targetNode.setScale(new Pair(sx, sy));
    }
    @Override public boolean FinishedCondition() { return presentFrame >= getTotalFrame() - 1; }
    @Override public void onEnd() { targetNode.setScale(to); finished = true; }
}