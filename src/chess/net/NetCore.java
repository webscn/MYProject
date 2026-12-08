package chess.net;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/** Function: 网络实现 —— UDP 探测/房间发现 + TCP 建房/入房/收发; 不接触 Swing。
 *  <p>线程模型: UDP 监听一个守护线程; 每次 TCP 连接一个守护线程;
 *     所有对外事件只往 inbox 队列塞字符串, 由 EDT 的 pollReceived 取。
 */
final class NetCore
{
    static final int UDP_PORT = 5001;
    static final String MAGIC = "CHESSNET";
    static final String PROBE = MAGIC + " PROBE";
    static final String ROOM_PREFIX = "ROOM ";

    private final ConcurrentLinkedQueue<String> inbox = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean receiving = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final AtomicBoolean hostAlive = new AtomicBoolean(false);

    private volatile DatagramSocket udpSocket;
    private volatile Thread udpThread;
    private volatile ServerSocket serverSocket;
    private volatile Thread acceptThread;
    private volatile Socket peer;
    private volatile PrintWriter peerOut;
    private volatile Thread readerThread;
    private volatile int hostPort;
    private volatile String displayName;

    /** Function: 设置房间显示名(应用内登录名), 未登录时为空 —— 由大厅在进入时写入。 */
    void setDisplayName(String name)
    {
        this.displayName = name == null ? "" : name.trim();
    }

    void setReceiving(boolean on)
    {
        if (closed.get())
        {
            return;
        }
        receiving.set(on);
        if (on)
        {
            startUdpIfNeeded();
            sendProbe();
        }
    }

    String pollReceived()
    {
        return inbox.poll();
    }

    boolean sendMove(String line)
    {
        PrintWriter out = peerOut;
        Socket p = peer;
        if (out == null || p == null || p.isClosed())
        {
            return false;
        }
        try
        {
            out.println(line);
            return !out.checkError();
        }
        catch (RuntimeException e)
        {
            return false;
        }
    }

    /** Function: 回退到第几手(0=回到开局, 1=回到第1手后), 通过联机通道发给对方; 无连接返回 false。 */
    boolean sendUndo(int moveIndex)
    {
        return sendMove("UNDO " + moveIndex);
    }

    void hostGame()
    {
        if (closed.get())
        {
            return;
        }
        closePeer();
        stopUdp();
        try
        {
            serverSocket = new ServerSocket(0);
            hostPort = serverSocket.getLocalPort();
            hostAlive.set(true);
            startAcceptThread();
            startUdpIfNeeded();
        }
        catch (IOException e)
        {
            inbox.offer("HOST_FAILED");
        }
    }

    boolean joinRoom(String roomLine)
    {
        if (closed.get() || roomLine == null || !roomLine.startsWith(ROOM_PREFIX))
        {
            return false;
        }
        String body = roomLine.substring(ROOM_PREFIX.length());
        int at = body.lastIndexOf('@');
        int colon = body.lastIndexOf(':');
        if (at <= 0 || colon <= at + 1)
        {
            return false;
        }
        String ip = body.substring(at + 1, colon);
        int port;
        try
        {
            port = Integer.parseInt(body.substring(colon + 1));
        }
        catch (NumberFormatException e)
        {
            return false;
        }
        closePeer();
        receiving.set(false);
        try
        {
            Socket s = new Socket();
            s.connect(new InetSocketAddress(ip, port), 3000);
            s.setTcpNoDelay(true);
            peer = s;
            peerOut = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            startReader(s);
            inbox.offer("CONNECTED");
            return true;
        }
        catch (IOException e)
        {
            inbox.offer("JOIN_FAILED");
            return false;
        }
    }

    /** Function: 连上后进入对局 —— 停发现并拆房, 但保留已建立的 peer 连接用于走子。 */
    void enterRoom()
    {
        receiving.set(false);
        hostAlive.set(false);
        stopUdp();
        if (serverSocket != null)
        {
            try { serverSocket.close(); } catch (IOException ignored) { }
            serverSocket = null;
        }
        hostPort = 0;
        if (acceptThread != null)
        {
            acceptThread.interrupt();
            acceptThread = null;
        }
    }

    /** Function: 退出大厅时拆房并停发现, 但不置 closed, 之后可再进大厅重建。 */
    void leave()
    {
        receiving.set(false);
        hostAlive.set(false);
        closePeer();
        stopUdp();
        if (serverSocket != null)
        {
            try { serverSocket.close(); } catch (IOException ignored) { }
            serverSocket = null;
        }
        hostPort = 0;
        if (acceptThread != null)
        {
            acceptThread.interrupt();
            acceptThread = null;
        }
    }

    void close()
    {
        if (!closed.compareAndSet(false, true))
        {
            return;
        }
        leave();
    }

    // ---- 内部 ----

    private void startUdpIfNeeded()
    {
        if (udpSocket != null && !udpSocket.isClosed())
        {
            return;
        }
        try
        {
            udpSocket = new DatagramSocket(null);
            udpSocket.setReuseAddress(true);
            // 服务器独占固定 5001 收探测; 访客用随机端口"发问+等答", 不碰 5001,
            // 否则单机双开时两进程抢同一 5001 会互相接管接收权, 发现失效。
            udpSocket.bind(hostAlive.get()
                    ? new java.net.InetSocketAddress(UDP_PORT)
                    : new java.net.InetSocketAddress(0));
            udpSocket.setBroadcast(true);
            udpSocket.setSoTimeout(1500);
            udpThread = new Thread(this::udpLoop, "net-udp");
            udpThread.setDaemon(true);
            udpThread.start();
        }
        catch (SocketException e)
        {
            udpSocket = null;
        }
    }

    private void stopUdp()
    {
        if (udpSocket != null)
        {
            udpSocket.close();
            udpSocket = null;
        }
        if (udpThread != null)
        {
            udpThread.interrupt();
            udpThread = null;
        }
    }

    private void udpLoop()
    {
        byte[] buf = new byte[2048];
        while (!closed.get() && udpSocket != null && !udpSocket.isClosed())
        {
            DatagramPacket packet = new DatagramPacket(buf, buf.length);
            try
            {
                udpSocket.receive(packet);
            }
            catch (SocketTimeoutException e)
            {
                continue;
            }
            catch (IOException e)
            {
                break;
            }
            String msg = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8).trim();
            if (PROBE.equals(msg))
            {
                if (hostAlive.get())
                {
                    replyProbe(packet.getAddress(), packet.getPort());
                }
                continue;
            }
            if (MAGIC.equals(msg))
            {
                continue;
            }
            if (msg.startsWith(ROOM_PREFIX) && receiving.get())
            {
                inbox.offer(msg);
            }
        }
    }

    private void sendProbe()
    {
        DatagramSocket s = udpSocket;
        if (s == null || s.isClosed())
        {
            return;
        }
        try
        {
            byte[] data = PROBE.getBytes(StandardCharsets.UTF_8);
            DatagramPacket p = new DatagramPacket(data, data.length, InetAddress.getByName("255.255.255.255"), UDP_PORT);
            s.send(p);
            // 有些网卡广播不回环到本机, 补一条本机探测, 保证单机自测/单机建房能发现。
            DatagramPacket self = new DatagramPacket(data, data.length, InetAddress.getLoopbackAddress(), UDP_PORT);
            s.send(self);
        }
        catch (IOException ignored)
        {
        }
    }

    private void replyProbe(InetAddress to, int port)
    {
        DatagramSocket s = udpSocket;
        if (s == null || s.isClosed())
        {
            return;
        }
        try
        {
            String room = ROOM_PREFIX + hostName() + "@" + hostAddress() + ":" + hostPort;
            byte[] data = room.getBytes(StandardCharsets.UTF_8);
            // 回复到探测包的源端口(访客的随机端口), 而不是写死 5001 —— 这是单机双开能发现的关键。
            s.send(new DatagramPacket(data, data.length, to, port));
        }
        catch (IOException ignored)
        {
        }
    }

    private String hostName()
    {
        String name = displayName == null || displayName.isEmpty() ? "unregistered" : displayName;
        return name.replace('@', '_').replace(':', '_').trim();
    }
    private String hostAddress()
    {
        try
        {
            for (Enumeration<NetworkInterface> ifs = NetworkInterface.getNetworkInterfaces(); ifs != null && ifs.hasMoreElements(); )
            {
                NetworkInterface nif = ifs.nextElement();
                if (nif.isLoopback() || !nif.isUp())
                {
                    continue;
                }
                for (Enumeration<InetAddress> addrs = nif.getInetAddresses(); addrs.hasMoreElements(); )
                {
                    InetAddress a = addrs.nextElement();
                    if (a instanceof Inet4Address && !a.isLoopbackAddress())
                    {
                        return a.getHostAddress();
                    }
                }
            }
            return "127.0.0.1";
        }
        catch (IOException e)
        {
            return "127.0.0.1";
        }
    }

    private void startAcceptThread()
    {
        acceptThread = new Thread(() ->
        {
            while (!closed.get() && serverSocket != null && !serverSocket.isClosed())
            {
                try
                {
                    Socket s = serverSocket.accept();
                    closePeer();
                    peer = s;
                    peerOut = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
                    startReader(s);
                    inbox.offer("CONNECTED");
                }
                catch (IOException e)
                {
                    break;
                }
            }
        }, "net-accept");
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    private void startReader(Socket s)
    {
        if (readerThread != null)
        {
            readerThread.interrupt();
        }
        readerThread = new Thread(() ->
        {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8)))
            {
                String line;
                while (!closed.get() && (line = in.readLine()) != null)
                {
                    inbox.offer(line);
                }
            }
            catch (IOException ignored)
            {
            }
            finally
            {
                if (peer == s)
                {
                    inbox.offer("DISCONNECTED");
                    closePeer();
                }
            }
        }, "net-reader");
        readerThread.setDaemon(true);
        readerThread.start();
    }

    private void closePeer()
    {
        if (peerOut != null)
        {
            peerOut.close();
            peerOut = null;
        }
        if (peer != null)
        {
            try { peer.close(); } catch (IOException ignored) { }
            peer = null;
        }
    }
}
