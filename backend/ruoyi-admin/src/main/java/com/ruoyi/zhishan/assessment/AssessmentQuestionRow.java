package com.ruoyi.zhishan.assessment;

import java.time.LocalDateTime;

/** M9 测评题目（assessment_question）：options 为 JSON 数组 [{key,label,score}]。 */
public class AssessmentQuestionRow {
    private Long id;
    private Long assessmentId;
    private Integer seq;
    private String type;
    private String title;
    private String options;
    private String scoreRule;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAssessmentId() { return assessmentId; }
    public void setAssessmentId(Long assessmentId) { this.assessmentId = assessmentId; }
    public Integer getSeq() { return seq; }
    public void setSeq(Integer seq) { this.seq = seq; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getOptions() { return options; }
    public void setOptions(String options) { this.options = options; }
    public String getScoreRule() { return scoreRule; }
    public void setScoreRule(String scoreRule) { this.scoreRule = scoreRule; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
