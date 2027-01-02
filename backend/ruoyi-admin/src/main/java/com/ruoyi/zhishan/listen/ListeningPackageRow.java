package com.ruoyi.zhishan.listen;

/** listening_package 表行对象（TK-032 / TK-033；DATA-001 §3.2）。 */
public class ListeningPackageRow {
    public static final String STATUS_ON_SALE = "ON_SALE";
    public static final String STATUS_OFF_SHELF = "OFF_SHELF";

    private Long id;
    private Long counselorId;
    private String name;
    private Long priceCent;
    private Integer durationMin;
    private Boolean isWelfare;
    private String status;

    public long priceCentValue() { return priceCent == null ? 0L : priceCent; }
    public int durationMinValue() { return durationMin == null ? 0 : durationMin; }
    public boolean welfare() { return Boolean.TRUE.equals(isWelfare); }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCounselorId() { return counselorId; }
    public void setCounselorId(Long counselorId) { this.counselorId = counselorId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Long getPriceCent() { return priceCent; }
    public void setPriceCent(Long priceCent) { this.priceCent = priceCent; }
    public Integer getDurationMin() { return durationMin; }
    public void setDurationMin(Integer durationMin) { this.durationMin = durationMin; }
    public Boolean getIsWelfare() { return isWelfare; }
    public void setIsWelfare(Boolean isWelfare) { this.isWelfare = isWelfare; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}