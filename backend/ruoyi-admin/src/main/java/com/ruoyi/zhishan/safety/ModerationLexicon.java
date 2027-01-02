package com.ruoyi.zhishan.safety;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 内容安全词库与规则（TK-055 / PRD 7.8 / NFR-010）。
 * 判定优先级：CRISIS（自伤 / 自杀高风险，放行并展示危机干预卡片）> OFF_SITE（手机号 / 微信号 / QQ / 二维码 / 外链，拦截）
 * > SENSITIVE（违法违规敏感词，拦截）。纯函数、无外部依赖；仅对 TEXT 消息生效，开关 moderation.text 默认 true。
 */
public final class ModerationLexicon {
    public static final String TYPE_CRISIS = "CRISIS";
    public static final String TYPE_OFF_SITE = "OFF_SITE";
    public static final String TYPE_SENSITIVE = "SENSITIVE";

    public static final List<String> CRISIS_TERMS = List.of(
            "自杀", "自伤", "自残", "割腕", "跳楼", "轻生", "不想活", "活不下去", "结束生命",
            "了结自己", "我想死", "想寻死", "吞安眠药", "上吊");

    public static final List<String> SENSITIVE_TERMS = List.of(
            "赌博", "博彩", "毒品", "冰毒", "色情", "招嫖", "嫖娼", "刷单", "代刷", "办证",
            "假证", "枪支", "代孕", "裸聊", "援交", "高利贷", "洗钱", "诈骗");

    private static final Pattern PHONE = Pattern.compile("(?<!\\d)(?:\\+?86[\\s-]?)?1[3-9]\\d(?:[\\s-]?\\d{4}){2}(?!\\d)");
    private static final Pattern WECHAT_ID = Pattern.compile(
            "(?i)(?:微信|威信|薇信|vx|wx|weixin|wechat)\\s*(?:号|id)?\\s*[:：]?\\s*[a-zA-Z][-_a-zA-Z0-9]{5,19}");
    private static final Pattern WECHAT_SOLICIT = Pattern.compile(
            "(?i)(?:加|添加|私加|私聊|联系).{0,6}(?:微信|威信|薇信|vx|wx|qq|二维码)|(?:微信|威信|薇信|vx|wx|qq)\\s*号|扫.{0,4}二维码|二维码.{0,4}(?:加|联系|私聊)");
    private static final Pattern QQ = Pattern.compile("(?i)(?:qq|扣扣)\\s*(?:号|群)?\\s*[:：]?\\s*[1-9]\\d{4,11}");
    private static final Pattern URL = Pattern.compile("(?i)https?://[^\\s]{4,}|www\\.[a-z0-9-]{2,}\\.[a-z]{2,}");

    private ModerationLexicon() {}

    /** 命中结果：eventType / ruleCode / matchedText（已脱敏，可安全落库）/ excerpt（已脱敏，≤120 字）。 */
    public record Match(String eventType, String ruleCode, String matchedText, String excerpt) {
        public boolean crisis() { return TYPE_CRISIS.equals(eventType); }
        public boolean blocked() { return !crisis(); }
    }

    public static Match detect(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String text = Normalizer.normalize(raw, Normalizer.Form.NFKC).trim();
        for (String term : CRISIS_TERMS) {
            if (text.contains(term)) {
                return new Match(TYPE_CRISIS, "CRISIS_KEYWORD", term, excerpt(text));
            }
        }
        Matcher m = PHONE.matcher(text);
        if (m.find()) return new Match(TYPE_OFF_SITE, "OFF_SITE_PHONE", maskPhone(m.group()), excerpt(text));
        m = WECHAT_ID.matcher(text);
        if (m.find()) return new Match(TYPE_OFF_SITE, "OFF_SITE_WECHAT", "微信号已识别", excerpt(text));
        m = QQ.matcher(text);
        if (m.find()) return new Match(TYPE_OFF_SITE, "OFF_SITE_QQ", "QQ号已识别", excerpt(text));
        m = WECHAT_SOLICIT.matcher(text);
        if (m.find()) return new Match(TYPE_OFF_SITE, "OFF_SITE_CONTACT", "站外联系引导", excerpt(text));
        m = URL.matcher(text);
        if (m.find()) return new Match(TYPE_OFF_SITE, "OFF_SITE_URL", "外部链接", excerpt(text));
        for (String term : SENSITIVE_TERMS) {
            if (text.contains(term)) {
                return new Match(TYPE_SENSITIVE, "SENSITIVE_KEYWORD", term, excerpt(text));
            }
        }
        return null;
    }

    /** 脱敏摘要：先替换联系方式 / 外链，再截断，避免安全事件表留存完整手机号、微信号、链接。 */
    public static String excerpt(String text) {
        if (text == null) return null;
        String s = Normalizer.normalize(text, Normalizer.Form.NFKC);
        s = PHONE.matcher(s).replaceAll("[手机号已脱敏]");
        s = WECHAT_ID.matcher(s).replaceAll("[微信号已脱敏]");
        s = QQ.matcher(s).replaceAll("[QQ号已脱敏]");
        s = URL.matcher(s).replaceAll("[链接已脱敏]");
        return s.length() > 120 ? s.substring(0, 120) + "…" : s;
    }

    private static String maskPhone(String phone) {
        String digits = phone.replaceAll("\\D", "");
        if (digits.length() < 7) return "手机号已识别";
        String tail = digits.substring(digits.length() - 4);
        String head = digits.length() >= 11 ? digits.substring(0, 3) : digits.substring(0, 1);
        return head + "****" + tail;
    }

    /** 配置值解析工具：true / 1 / yes 视为开启，其余按给定默认。 */
    public static boolean bool(String raw, boolean fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        String v = raw.trim().toLowerCase(Locale.ROOT);
        if ("true".equals(v) || "1".equals(v) || "yes".equals(v)) return true;
        if ("false".equals(v) || "0".equals(v) || "no".equals(v)) return false;
        return fallback;
    }

    /** 危机干预卡片（会话内展示；热线口径与测评报告 helpEntry 的 12356 保持一致）。 */
    public static Map<String, Object> crisisCard(Long eventId, String createdAt) {
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("type", "CRISIS_INTERVENTION");
        card.put("title", "我们关心你此刻的安全");
        card.put("message", "如果你正处于危险或极度痛苦中，请立即联系专业人员或身边可信任的人；你并不孤单。");
        Map<String, Object> national = new LinkedHashMap<>();
        national.put("name", "全国心理援助热线");
        national.put("phone", "12356");
        Map<String, Object> emergency = new LinkedHashMap<>();
        emergency.put("name", "紧急医疗救助");
        emergency.put("phone", "120");
        Map<String, Object> police = new LinkedHashMap<>();
        police.put("name", "报警求助");
        police.put("phone", "110");
        card.put("hotlines", List.of(national, emergency, police));
        Map<String, Object> help = new LinkedHashMap<>();
        help.put("label", "查看求助资源");
        help.put("action", "OPEN_HELP");
        help.put("path", "/pages/help/index");
        card.put("helpEntry", help);
        card.put("eventId", eventId);
        card.put("createdAt", createdAt);
        return card;
    }
}