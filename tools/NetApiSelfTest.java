import chess.net.NetApi;

/** Headless smoke test: host -> poll ROOM -> join -> send -> receive. */
public final class NetApiSelfTest
{
    public static void main(String[] args) throws Exception
    {
        NetApi host = NetApi.getInstance();
        host.hostGame();
        host.setReceiving(true);

        String room = null;
        long deadline = System.currentTimeMillis() + 4000;
        while (room == null && System.currentTimeMillis() < deadline)
        {
            String line;
            while ((line = host.pollReceived()) != null)
            {
                if (line.startsWith("ROOM "))
                {
                    room = line;
                }
            }
            Thread.sleep(50);
        }
        if (room == null)
        {
            System.out.println("FAIL: no ROOM discovered");
            host.close();
            System.exit(1);
        }
        System.out.println("ROOM=" + room);

        NetApi guest = newGuest();
        System.out.println("JOIN=" + guest.joinRoom(room));
        Thread.sleep(200);

        String sent = "MOVE 15 15";
        System.out.println("SEND=" + guest.sendMove(sent));
        Thread.sleep(200);

        String got = null;
        deadline = System.currentTimeMillis() + 2000;
        while (got == null && System.currentTimeMillis() < deadline)
        {
            String line;
            while ((line = host.pollReceived()) != null)
            {
                if (line.startsWith("MOVE"))
                {
                    got = line;
                }
            }
            Thread.sleep(50);
        }
        System.out.println("GOT=" + got);
        boolean pass = sent.equals(got);
        System.out.println(pass ? "PASS" : "FAIL: echo mismatch");

        guest.close();
        host.close();
        System.exit(pass ? 0 : 1);
    }

    private static NetApi newGuest() throws Exception
    {
        java.lang.reflect.Constructor<NetApi> c = NetApi.class.getDeclaredConstructor();
        c.setAccessible(true);
        return c.newInstance();
    }
}
