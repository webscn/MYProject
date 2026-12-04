package framework;

/** Function: 框架与内容之间唯一的接口。内容方启动时 install 自己,
 *           框架只通过这里问"当前根节点是谁", 因此 framework 包永不 import 内容包。
 *  <p>Caller: 内容层启动时 install 自身; framework.InputRouter 命中测试时 getRoot */
public final class AppBinding
{
    public interface RootProvider
    {
        Node getRoot();
    }

    private static RootProvider host = null;

    private AppBinding()
    {
    }

    public static void install(RootProvider h)
    {
        host = h;
    }

    public static void uninstall()
    {
        host = null;
    }

    /** 未安装(框架自测, 或内容尚未初始化)时返回 null, 调用方按"没有场景"处理 */
    public static Node getRoot()
    {
        return host == null ? null : host.getRoot();
    }
}
