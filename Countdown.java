public class Countdown implements Animation
{
    private final Runnable action;
    private final long totalFrame;
    private long presentFrame;
    private boolean done; public boolean done(){return done; }
    public Countdown(long totalFrame, Runnable action)
    {
        this.totalFrame = Math.max(1, totalFrame);
        this.action = action;
        this.presentFrame = 0;
    }
    public void tick()
    {
        if (presentFrame + 1 >= totalFrame)
        {
            action.run();
            done = true;
        }
        else
        {
            presentFrame++;
        }
    }
    public void dispose() {}
}
