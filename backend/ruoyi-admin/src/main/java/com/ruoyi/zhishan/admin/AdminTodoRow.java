package com.ruoyi.zhishan.admin;

import java.time.LocalDateTime;

/** 管理工作台待办原始行（TK-042）：id / title / submittedAt / deadlineAt（派单异常用 timeout_at）。 */
public class AdminTodoRow {
    private Long id;
    private String title;
    private LocalDateTime submittedAt;
    private LocalDateTime deadlineAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getDeadlineAt() { return deadlineAt; }
    public void setDeadlineAt(LocalDateTime deadlineAt) { this.deadlineAt = deadlineAt; }
}
