package com.ruoyi.zhishan.im;

import java.util.*;

/** TC-224 domain simulation: offline queue, reconnect replay in order, no duplicates. */
public final class WeakNetworkOutbox {
    public record Msg(long seq, String text) {}
    public static final int MAX_SYNC_SECONDS = 5;
    private final List<Msg> server = new ArrayList<>();
    private final List<Msg> pending = new ArrayList<>();
    private int seq = 0;
    private boolean connected = true;
    private boolean networkErrorShown = false;

    public void disconnect() { connected = false; networkErrorShown = true; }
    public void send(String text) { ++seq; var m = new Msg(seq, text); if (connected) server.add(m); else pending.add(m); }
    public void reconnect() { connected = true; server.addAll(pending); pending.clear(); networkErrorShown = false; }
    public List<Msg> messages() { return List.copyOf(server); }
    public boolean networkErrorShown() { return networkErrorShown; }
    public int pendingCount() { return pending.size(); }
}
