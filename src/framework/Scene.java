package framework;

public class Scene
{
    private final String name;
    private final Node root = new Node();
    private Runnable enterAction = () -> {};
    private Runnable exitAction = () -> {};
    private Runnable resetAction = () -> {};
    private Runnable exitRequest = () -> {};

    public Scene(String name)
    {
        this.name = name;
    }

    public String getName() { return name; }
    public Node getRoot() { return root; }
    public Scene setOnEnter(Runnable r) { enterAction = r == null ? () -> {} : r; return this; }
    public Scene setOnExit(Runnable r) { exitAction = r == null ? () -> {} : r; return this; }
    public Scene setOnReset(Runnable r) { resetAction = r == null ? () -> {} : r; return this; }
    public Scene setExitRequest(Runnable r) { exitRequest = r == null ? () -> {} : r; return this; }

    public void enter() { enterAction.run(); }
    public void exit() { exitAction.run(); }
    public void reset() { resetAction.run(); }
    public void requestExit() { exitRequest.run(); }
}
