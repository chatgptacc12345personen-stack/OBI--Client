package de.onyx.cosmetics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.onyx.cosmetics.mixin.IntegratedServerAccessor;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.NetworkUtils;
import net.minecraft.server.integrated.IntegratedServer;

/**
 * Carries a party into the leader's singleplayer world without any router settings: the world only listens on
 * this computer, and the OBI server passes the (already encrypted) Minecraft connection on to the party members.
 * Mojang checks every joining player as on any online server.
 */
final class ObiTunnel {
    private ObiTunnel() {}

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final InetAddress HERE = InetAddress.getLoopbackAddress();

    private static WebSocket pipe(String room, WebSocket.Listener l) {
        return HTTP.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10)).header("Authorization", "Bearer " + ObiSocial.token())
            .buildAsync(URI.create(ObiSocial.url().replaceFirst("^http", "ws") + "/pipe/" + room), l).join();
    }

    private static void thread(String name, Runnable r) {
        Thread t = new Thread(r, "OBI " + name);
        t.setDaemon(true);
        t.start();
    }

    private static void quiet(AutoCloseable c) {
        try {
            if (c != null) c.close();
        } catch (Exception ignored) {
        }
    }

    /** Sends one after another: the Java WebSocket takes no second message before the first is out. */
    private static void send(WebSocket ws, ByteBuffer b) {
        synchronized (ws) {
            ws.sendBinary(b, true).join();
        }
    }

    /** Puts split messages together. */
    private abstract static class Messages implements WebSocket.Listener {
        private final ByteArrayOutputStream part = new ByteArrayOutputStream();
        private final StringBuilder text = new StringBuilder();

        abstract void data(byte[] b);

        void text(String s) {}

        abstract void ended();

        @Override
        public CompletionStage<?> onBinary(WebSocket ws, ByteBuffer d, boolean last) {
            byte[] b = new byte[d.remaining()];
            d.get(b);
            part.writeBytes(b);
            if (last) {
                byte[] all = part.toByteArray();
                part.reset();
                data(all);
            }
            ws.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence d, boolean last) {
            text.append(d);
            if (last) {
                String s = text.toString();
                text.setLength(0);
                text(s);
            }
            ws.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
            ended();
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable e) {
            ended();
        }
    }

    // ------------------------------------------------------------------ the leader's side

    /** The world's end of the tunnel: every guest becomes a local connection to the world. */
    static final class Host extends Messages {
        private final Map<Integer, Socket> guests = new ConcurrentHashMap<>();
        private final int port;
        private volatile WebSocket ws;
        volatile boolean closed, open;

        Host(String room, int port) {
            this.port = port;
            thread("party host", () -> {
                try {
                    pipe(room, this);
                    open = true;
                } catch (RuntimeException e) {
                    OnyxCosmetics.LOG.warn("OBI party: tunnel: {}", e.toString());
                    closed = true;
                }
            });
        }

        @Override
        public void onOpen(WebSocket w) {
            ws = w;
            if (closed) w.abort();
            else w.request(1);
        }

        @Override
        void text(String s) {
            JsonObject o = JsonParser.parseString(s).getAsJsonObject();
            int n = o.get("n").getAsInt();
            if (o.get("t").getAsString().equals("close")) {
                quiet(guests.remove(n));
                return;
            }
            try {
                Socket sock = new Socket(HERE, port);
                sock.setTcpNoDelay(true);
                guests.put(n, sock);
                thread("party guest " + n, () -> back(n, sock));
            } catch (IOException e) {
                OnyxCosmetics.LOG.warn("OBI party: guest: {}", e.toString());
            }
        }

        /** World to guest. */
        private void back(int n, Socket sock) {
            byte[] buf = new byte[32 * 1024];
            buf[0] = (byte) (n >> 8);
            buf[1] = (byte) n;
            try {
                for (int k; (k = sock.getInputStream().read(buf, 2, buf.length - 2)) > 0; ) send(ws, ByteBuffer.wrap(buf, 0, k + 2));
            } catch (IOException | RuntimeException ignored) {
            }
            quiet(sock);
            if (guests.remove(n, sock) && !closed) {
                try {
                    synchronized (ws) {
                        ws.sendText("{\"t\":\"close\",\"n\":" + n + "}", true).join();
                    }
                } catch (RuntimeException ignored) {
                }
            }
        }

        @Override
        void data(byte[] b) {
            if (b.length < 3) return;
            Socket s = guests.get((b[0] & 255) << 8 | b[1] & 255);
            if (s == null) return;
            try {
                s.getOutputStream().write(b, 2, b.length - 2);
            } catch (IOException e) {
                quiet(s);
            }
        }

        @Override
        void ended() {
            close();
        }

        void close() {
            closed = true;
            guests.values().forEach(ObiTunnel::quiet);
            guests.clear();
            WebSocket w = ws;
            if (w != null) w.abort();
        }
    }

    // ------------------------------------------------------------------ a member's side

    /** A port on this computer that leads into the leader's world. */
    static final class Guest {
        private final ServerSocket server;
        final String room;

        Guest(String room) throws IOException {
            this.room = room;
            server = new ServerSocket(0, 4, HERE);
            thread("party door", () -> {
                try {
                    while (true) {
                        Socket s = server.accept();
                        thread("party way", () -> carry(s));
                    }
                } catch (IOException closed) {
                    // the door was shut
                }
            });
        }

        int port() {
            return server.getLocalPort();
        }

        private void carry(Socket s) {
            WebSocket ws = null;
            try {
                s.setTcpNoDelay(true);
                ws = pipe(room, new Messages() {
                    @Override
                    void data(byte[] b) {
                        try {
                            s.getOutputStream().write(b);
                        } catch (IOException e) {
                            quiet(s);
                        }
                    }

                    @Override
                    void ended() {
                        quiet(s);
                    }
                });
                byte[] buf = new byte[32 * 1024];
                for (int k; (k = s.getInputStream().read(buf)) > 0; ) send(ws, ByteBuffer.wrap(buf, 0, k));
            } catch (IOException | RuntimeException e) {
                OnyxCosmetics.LOG.info("OBI party: way closed: {}", e.toString());
            }
            quiet(s);
            if (ws != null) ws.abort();
        }

        void close() {
            quiet(server);
        }
    }

    // ------------------------------------------------------------------ once per tick

    private static Host host;
    private static String hostRoom;
    private static boolean asked;
    private static long retryAt;
    /** This world is open for the party only, not for the LAN. */
    static boolean partyOnly;
    static Guest guest;

    /** The player is in the leader's world through the tunnel. */
    static boolean inside(MinecraftClient mc) {
        var e = mc.getCurrentServerEntry();
        return guest != null && e != null && e.address.equals("127.0.0.1:" + guest.port());
    }

    /** Lets this world be reached from this computer only. Returns its port, or -1. */
    static int open(MinecraftClient mc, IntegratedServer server) {
        if (server.isRemote()) return server.getServerPort();
        try {
            int port = NetworkUtils.findLocalPort();
            mc.getNetworkHandler().fetchProfileKey(); // so the party can chat with signed messages
            server.getNetworkIo().bind(HERE, port);
            ((IntegratedServerAccessor) server).obi$lanPort(port);
            partyOnly = true;
            server.getPlayerManager().setCheatsAllowed(false); // guests get no commands
            return port;
        } catch (IOException | RuntimeException e) {
            OnyxCosmetics.LOG.warn("OBI party: could not open the world: {}", e.toString());
            return -1;
        }
    }

    static boolean hosting() {
        return host != null && host.open && !host.closed;
    }

    static void tick(MinecraftClient mc) {
        IntegratedServer server = mc.getServer();
        ObiSocial.Party p = ObiSocial.party;
        boolean want = server != null && mc.player != null && mc.world != null && !ObiStage.owning() && p != null && p.members().size() > 1
            && p.leader().equals(ObiSocial.me) && ObiSocial.connected();
        long now = Kit.ms();
        if (want && host != null && host.closed) { // the tunnel broke: a fresh one
            asked = false;
            host = null;
            retryAt = now + 5000;
        }
        if (want && !asked && now > retryAt) {
            asked = true;
            if (open(mc, server) < 0) retryAt = Long.MAX_VALUE;
            else {
                hostRoom = p.host() == null ? null : p.host().room(); // an old room, not ours
                ObiSocial.world(true);
            }
        }
        if (want && asked && p.host() != null && p.host().id().equals(ObiSocial.me) && !p.host().room().equals(hostRoom) && server.isRemote()) {
            hostRoom = p.host().room();
            if (host != null) host.close();
            host = new Host(hostRoom, server.getServerPort());
        }
        if (!want && (asked || host != null)) {
            asked = false;
            hostRoom = null;
            if (host != null) host.close();
            host = null;
            if (ObiSocial.connected() && p != null) ObiSocial.world(false);
        }
        if (server == null) partyOnly = false;
        if (server == null) retryAt = Math.min(retryAt, now);
        // the door into a closed world shuts
        if (guest != null && mc.world == null && (p == null || p.host() == null || !p.host().room().equals(guest.room))) {
            guest.close();
            guest = null;
        }
    }
}
