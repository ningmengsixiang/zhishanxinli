package com.ruoyi.zhishan.counselor;

import java.time.Instant;

/** counselor_album 表行对象（V2 迁移；PRD 5.11 / API-COUNSELOR-14）。 */
public class CounselorAlbumRow {
    private Long id;
    private Long counselorId;
    private String imageUrl;
    private String title;
    private Integer sortOrder;
    private Integer isCover;
    private Instant createdAt;
    private Instant updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCounselorId() { return counselorId; }
    public void setCounselorId(Long counselorId) { this.counselorId = counselorId; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public Integer getIsCover() { return isCover; }
    public void setIsCover(Integer isCover) { this.isCover = isCover; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}