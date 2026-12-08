package chess.net;

/** Function: 网络薄壳接口 —— 只搬运纯文本, 不解析任何棋规。
 *  <p>用法: 进大厅 setReceiving(true) 扫房间; pollReceived() 取一行;
 *        新建房间 hostGame(); 双击房间 joinRoom(那行 ROOM 文本);
 *        有连接后 sendMove(任意文本); 退出时 close()。
 *  <p>pollReceived 吐出的行: ROOM 名@IP:端口 / CONNECTED / DISCONNECTED / HOST_FAILED / JOIN_FAILED / 对端原文。
 *  <p>所有方法可在 EDT 调用; 内部线程不碰 Swing, 只往队列塞字符串。
 */
public final class NetApi
{
    private static final NetApi INSTANCE = new NetApi();
    private final NetCore core = new NetCore();

    private NetApi()
    {
    }

    public static NetApi getInstance()
    {
        return INSTANCE;
    }

    /** Function: 设是否接收发现包; true 时顺带扫一遍房间(广播探测)。 */
    public void setReceiving(boolean on)
    {
        core.setReceiving(on);
    }

    /** Function: 设置房间显示名(应用内登录名), 未登录时为空; 由大厅进入时调用。 */
    public void setDisplayName(String name)
    {
        core.setDisplayName(name);
    }

    /** Function: 取一条收到的文本行, 没有返回 null; 在 EDT 里轮询。 */
    public String pollReceived()
    {
        return core.pollReceived();
    }

    /** Function: 有连接才把一行原文发出去; 无连接返回 false。 */
    public boolean sendMove(String line)
    {
        return core.sendMove(line);
    }

    /** Function: 回退到第几手(0=回到开局, 1=回到第1手后), 通过联机通道发给对方; 无连接返回 false。 */
    public boolean sendUndo(int moveIndex)
    {
        return core.sendUndo(moveIndex);
    }

    /** Function: 本机开 TCP 监听并回应 UDP 探测, 成为房主。 */
    public void hostGame()
    {
        core.hostGame();
    }

    /** Function: 拿一条 ROOM 文本连过去; 连上返回 true。 */
    public boolean joinRoom(String roomLine)
    {
        return core.joinRoom(roomLine);
    }

    /** Function: 连上后进入对局 —— 停发现并拆房, 保留连接用于走子。 */
    public void enterRoom()
    {
        core.enterRoom();
    }

    /** Function: 退出大厅时关闭房间与发现; 不置单例 closed, 之后可再进大厅。 */
    public void leave()
    {
        core.leave();
    }

    /** Function: 关闭全部 socket 与线程; 切场景/退出时调用。 */
    public void close()
    {
        core.close();
    }
}
