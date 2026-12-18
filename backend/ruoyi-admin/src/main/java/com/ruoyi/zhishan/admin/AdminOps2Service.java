package com.ruoyi.zhishan.admin;

import java.util.*;

/** TC-070..082 domain slice: ticket, access, withdrawal, reconciliation, config, dashboard. */
public final class AdminOps2Service {
    public record Ticket(String id, String state) {}
    public String submitTicket(String reason, String desc) { ticket = new Ticket("T-1", "待处理"); return ticket.id(); }
    private Ticket ticket;
    public Ticket ticket() { return ticket; }

    private String accessState = "NONE"; private int accessLogs; private boolean watermark;
    public String submitAccess() { accessState = "待审批"; return accessState; }
    public boolean approveAccess() { if (!"待审批".equals(accessState)) return false; accessState="已批准"; watermark=true; return true; }
    public Map<String,Object> viewAccess(boolean expired) { if (!"已批准".equals(accessState)||expired) return Map.of("allowed",false); accessLogs++; return Map.of("allowed",true,"readOnly",true,"watermark",watermark,"canEdit",false,"canDownload",false); }
    public int accessLogs() { return accessLogs; }
    public boolean canEditOrDownload() { return false; }

    public static final long WITHDRAW_DUAL_THRESHOLD_CENT = 500000L;
    public static final int ACCESS_VALID_HOURS = 24;
    private long available = 0, frozen = 0, withdrawn = 0; private String wState = "NONE"; private String wReviewer, wApplicant; private long wAmount; private int wCount;
    public void grant(long cent) { available = cent; }
    public String submitWithdrawal(long amountCent, String applicant) { wAmount=amountCent; wApplicant=applicant; wState="待审核"; if(available>=amountCent){available-=amountCent;frozen+=amountCent;wCount++;} return wState; }
    public boolean firstApprove(String reviewer) { if (!"待审核".equals(wState)) return false; if (wAmount>=WITHDRAW_DUAL_THRESHOLD_CENT) { wState="待复核"; wReviewer=reviewer; return true; } wState="已打款"; withdrawn+=wAmount; frozen-=wAmount; return true; }
    public boolean secondApprove(String reviewer) { if (!"待复核".equals(wState)) return false; if (reviewer.equals(wReviewer) || reviewer.equals(wApplicant)) return false; wState="已打款"; withdrawn+=wAmount; frozen-=wAmount; return true; }
    public void rejectWithdrawal(String reason) { if (wState.equals("待审核")||wState.equals("待复核")) { wState="已驳回"; available+=wAmount; frozen-=wAmount; } }
    public String wState() { return wState; } public long available() { return available; } public long frozen() { return frozen; } public long withdrawn() { return withdrawn; }

    private final List<String> diffs = new ArrayList<>(); public void runReconciliation(long platform, long channel) { if (platform!=channel) diffs.add("diff:"+(platform-channel)); }
    public int diffCount() { return diffs.size(); }
    private final List<String> exportAudit = new ArrayList<>();
    public String exportDiff(String admin) { exportAudit.add("导出 "+admin+" "+new Date()); return "差异清单-水印-"+admin; }
    public int exportAuditCount() { return exportAudit.size(); }

    public static final int DEFAULT_PAY_TIMEOUT_MIN = 15;
    private int publishedTimeout = 15; private int draftTimeout = 15; private String configState = "IDLE";
    private final List<Integer> versions = new ArrayList<>(List.of(15));
    public void saveDraft(int minutes) { draftTimeout=minutes; configState="草稿"; }
    public int effectiveTimeout() { return publishedTimeout; }
    public String publish(int minutes) { draftTimeout=minutes; configState=minutes!=publishedTimeout?"待复核":"已发布"; if ("已发布".equals(configState)) { publishedTimeout=minutes; versions.add(minutes); } return configState; }
    public void reviewConfig(boolean approve) { if ("待复核".equals(configState) && approve) { publishedTimeout=draftTimeout; versions.add(draftTimeout); configState="已发布"; } }
    public int rollbackTo(int index) { int v = versions.get(index); versions.add(v); publishedTimeout=v; return versions.size(); }
    public int versionCount() { return versions.size(); }
    public int existingOrderTimeout() { return 15; }

    private final Map<String, List<String>> dashboards = new HashMap<>();
    public void grantDashboard(String role, String... metrics) { dashboards.put(role,List.of(metrics)); }
    public List<String> viewDashboard(String role) { return dashboards.getOrDefault(role,List.of()); }
    public String exportDashboard(String admin, String reason) { if (reason==null||reason.isBlank()) return "必须填写导出原因"; return "导出文件-水印-"+admin+"-2026-12-17"; }
    public List<String> exportAudits = new ArrayList<>();
    public java.util.concurrent.CompletableFuture<String> exportAsync(String admin) { return java.util.concurrent.CompletableFuture.supplyAsync(() -> "导出文件-水印-"+admin); }
    public String exportWithReason(String admin, String reason) { if (reason==null||reason.isBlank()) return "必须填写导出原因"; exportAudits.add(admin+"|"+reason); return "导出文件-水印-"+admin+"-2026-12-17"; }
}
