package com.ruoyi.zhishan.safety;
import java.util.*;
public final class ContentSafetyService {
    public static final String CRISIS_CARD = "危机干预热线卡片";
    public static final boolean DEFAULT_TEXT_WORD_FILTER = true;
    public static final boolean DEFAULT_IMAGE_OCR = false;
    public static final boolean DEFAULT_SPEECH_TRANSCRIPTION = false;
    public static final boolean DEFAULT_EXTERNAL_CONTACT = true;
    public record Result(boolean delivered, boolean crisisCard, boolean blocked, String reason, boolean eventLogged) {}
    private int events;
    private boolean crisisCardShown;
    public Result handle(String text) {
        boolean crisis = text.contains("自杀") || text.contains("自伤") || text.contains("想死");
        boolean external = text.matches(".*1\\d{10}.*") || text.contains("微信");
        if (crisis) { crisisCardShown = true; events++; return new Result(true, true, false, "", true); }
        if (external) { events++; return new Result(false, false, true, "请勿发送站外联系方式", true); }
        return new Result(true, false, false, "", false);
    }
    public int eventCount() { return events; }
    public boolean isCrisisCardShown() { return crisisCardShown; }
}
