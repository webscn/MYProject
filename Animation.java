public abstract class Animation 
{
    public Animation(int totalFrame, int presentFrame, Node targetNode)
    {
        this.targetNode = targetNode;
        this.totalFrame = totalFrame;
        this.presentFrame = presentFrame;
    }
    //-------------------------------animation lifecycle---------------------------------
    protected Node targetNode;            public Node getTargetNode(){return targetNode; }
        public void removeAnimation()
        {
            targetNode.removeAnimation(this);
            return;
        }
    //-------------------------------parameter---------------------------------
    protected int totalFrame = 0;   public int getTotalFrame(){return totalFrame; }
    protected int presentFrame = 0; public int getPresentFrame(){return presentFrame; }
                                    public double getPercent(){return presentFrame * 1.0 / totalFrame; }
                                        
    protected boolean infinite = false; public boolean getInfinite(){return infinite; }
        public Animation setInfinite(boolean infinite)
        {
            this.infinite = infinite;
            return this;
        }
    protected int remainedDelayFrame = 0;public int getDelayFrame(){return remainedDelayFrame; }
    public Animation setDelayFrame(int delayFrame)
    {
        this.remainedDelayFrame = delayFrame;
        return this;
    }
    protected boolean finished = false;  public boolean getFinished(){return finished; }
        public void setFinished(){this.finished = true; }   
    //---------------------------------update---------------------------------
    public void update()
    {
        if (remainedDelayFrame > 0)
        {
            remainedDelayFrame--;
            return;
        }
        if (presentFrame == 0)
        {
            onStart();
        }
        if (presentFrame >= totalFrame)
        {
            if (infinite)
            {
                presentFrame = 0;
            }
            else
            {
                return;
            }
        }
        onUpdate();
        if (FinishedCondition() || finished)
        {
            onEnd();
        }
        presentFrame++;
    }
    public abstract boolean FinishedCondition();
    public abstract void onStart();
    public abstract void onUpdate();
    public abstract void onEnd();
}
