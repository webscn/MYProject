public class Scene
{
    private final String name;
    private final Node root = new Node();
    private Runnable enterAction = () -> {};
    private Runnable exitAction = () -> {};
    private Runnable resetAction = () -> {};
    private Runnable exitRequest = () -> {}; // 场景"想离开"的出口: 去哪由装配方决定, 场景不写死目标名
    public Scene(String name)
    {
        this.name = name;
    }
    public String getName() { return name; }
    public Node getRoot() { return root; }
    public Scene setOnEnter(Runnable r) { enterAction = r == null ? () -> {} : r; return this; }
    public Scene setOnExit(Runnable r) { exitAction = r == null ? () -> {} : r; return this; }
    public Scene setReset(Runnable r) { resetAction = r == null ? () -> {} : r; return this; }
    public Scene setExitRequest(Runnable r) { exitRequest = r == null ? () -> {} : r; return this; }
    /** Function: 场景被切入时调; 放在切换动画的黑场中点之后
     *  <p>Caller: GameSystem.applyScene */
    public void enter() { enterAction.run(); }
    public void exit() { exitAction.run(); }
    /** Function: 重开(新局/读档后)调; 与 enter/exit 分开, 切回来不重置
     *  <p>Caller: 场景自己 */
    public void reset() { resetAction.run(); }
    /** Function: 场景/按钮喊"我要离开", 不指定去哪
     *  <p>Caller: 场景内的退出按钮 */
    public void requestExit() { exitRequest.run(); }
}
