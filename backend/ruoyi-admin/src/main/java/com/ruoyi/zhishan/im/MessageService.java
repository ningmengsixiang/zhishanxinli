package com.ruoyi.zhishan.im;

import java.util.*;

/** TC-034..037 domain slice: message sequence, recall window, read-only guard. */
public final class MessageService {
    public static final String READ_ONLY_MSG = "会话已结束，仅可查看";
    public static final String RECALLED_TEXT = "对方撤回了一条消息";
    public record Message(long seq, String content, String status, boolean recalled) {}
    private final List<Message> messages = new ArrayList<>();
    private final List<String> audit = new ArrayList<>();
    private int seq;
    private boolean readOnly;

    public void setReadOnly(boolean v) { readOnly = v; }
    public synchronized String send(String content) {
        if (readOnly) return READ_ONLY_MSG;
        messages.add(new Message(++seq, content, "已送达", false));
        return "";
    }
    public boolean recall(long seq, long ageSec) {
        if (ageSec > 120) return false;
        for (int i=0;i<messages.size();i++) if (messages.get(i).seq()==seq) {
            messages.set(i, new Message(seq, null, "已撤回", true)); audit.add("RECALL "+seq); return true;
        }
        return false;
    }
    public List<Message> messages() { return List.copyOf(messages); }
    public int messageCount() { return messages.size(); }
    public List<String> auditLog() { return List.copyOf(audit); }
    public Message message(long seq) { return messages.stream().filter(m->m.seq()==seq).findFirst().orElse(null); }
}
