package com.ruoyi.zhishan.admin.mapper;

import com.ruoyi.zhishan.admin.AdminReviewItem;
import com.ruoyi.zhishan.counselor.ReviewTaskRow;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** M11-TK044 审核队列只读聚合 Mapper（业务表为唯一事实源，与工作台待办口径一致）。 */
@Mapper
public interface AdminReviewMapper {

    String UNION = "SELECT CONCAT('CERT-', cc.id) AS id, "
            + "CASE WHEN cc.type = 'REAL_NAME' THEN 'REAL_NAME_CERT' ELSE 'PROFESSIONAL_CERT' END AS targetType, "
            + "cc.id AS targetId, "
            + "CASE cc.status WHEN 'PENDING' THEN 'PENDING' WHEN 'APPROVED' THEN 'APPROVED' WHEN 'REJECTED' THEN 'REJECTED' ELSE cc.status END AS reviewStatus, "
            + "cc.status AS bizStatus, "
            + "CONCAT(COALESCE(c.name, '咨询师'), ' · ', CASE cc.type WHEN 'REAL_NAME' THEN '实名认证' WHEN 'PUBLIC_WELFARE' THEN '公益解答师认证' WHEN 'LISTENER' THEN '倾听师认证' WHEN 'COUNSELOR' THEN '心理咨询师认证' WHEN 'SUPERVISOR' THEN '督导师认证' WHEN 'PSYCHIATRIST' THEN '精神科医师认证' ELSE cc.type END) AS title, "
            + "COALESCE(cc.submitted_at, cc.created_at) AS submittedAt, cc.reviewed_at AS reviewedAt, "
            + "cc.reason_code AS reasonCode, cc.reject_reason AS reasonText, cc.counselor_id AS ownerId "
            + "FROM counselor_cert cc LEFT JOIN counselor c ON c.id = cc.counselor_id "
            + "UNION ALL "
            + "SELECT CONCAT('PROFILE-', p.id) AS id, "
            + "CASE WHEN p.category LIKE 'PRACTICE_%' THEN 'PRACTICE_ARCHIVE' ELSE 'PROFILE_ITEM' END AS targetType, "
            + "p.id AS targetId, "
            + "CASE p.audit_status WHEN 'PENDING' THEN 'PENDING' WHEN 'APPROVED' THEN 'APPROVED' WHEN 'REJECTED' THEN 'REJECTED' ELSE p.audit_status END AS reviewStatus, "
            + "p.audit_status AS bizStatus, "
            + "CONCAT(COALESCE(c.name, '咨询师'), ' · ', COALESCE(p.category, '专业信息')) AS title, "
            + "COALESCE(p.updated_at, p.created_at) AS submittedAt, NULL AS reviewedAt, "
            + "p.reason_code AS reasonCode, p.reject_reason AS reasonText, p.counselor_id AS ownerId "
            + "FROM counselor_profile_item p LEFT JOIN counselor c ON c.id = p.counselor_id "
            + "UNION ALL "
            + "SELECT CONCAT('PRODUCT-', pr.id) AS id, 'PRODUCT' AS targetType, pr.id AS targetId, "
            + "CASE pr.status WHEN 'PENDING_REVIEW' THEN 'PENDING' WHEN 'ON_SALE' THEN 'APPROVED' WHEN 'REJECTED' THEN 'REJECTED' ELSE pr.status END AS reviewStatus, "
            + "pr.status AS bizStatus, COALESCE(pr.title, CONCAT('商品 #', pr.id)) AS title, "
            + "COALESCE(pr.updated_at, pr.created_at) AS submittedAt, NULL AS reviewedAt, "
            + "NULL AS reasonCode, pr.reject_reason AS reasonText, pr.counselor_id AS ownerId "
            + "FROM counselor_product pr "
            + "UNION ALL "
            + "SELECT CONCAT('CONTENT-', ct.id) AS id, 'CONTENT' AS targetType, ct.id AS targetId, "
            + "CASE ct.status WHEN 'DRAFT' THEN 'PENDING' WHEN 'PUBLISHED' THEN 'APPROVED' ELSE 'REJECTED' END AS reviewStatus, "
            + "ct.status AS bizStatus, ct.title AS title, COALESCE(ct.updated_at, ct.created_at) AS submittedAt, "
            + "NULL AS reviewedAt, NULL AS reasonCode, NULL AS reasonText, NULL AS ownerId "
            + "FROM content_item ct";

    String FILTER = "<if test='reviewStatus != null'> AND q.reviewStatus = #{reviewStatus}</if>"
            + "<if test='targetTypes != null and targetTypes.size() > 0'> AND q.targetType IN "
            + "<foreach collection='targetTypes' item='tt' open='(' separator=',' close=')'>#{tt}</foreach></if>"
            + "<if test='id != null'> AND q.id = #{id}</if>";

    @Select("<script>SELECT q.id, q.targetType, q.targetId, q.reviewStatus, q.bizStatus, q.title, q.submittedAt, "
            + "q.reviewedAt, q.reasonCode, q.reasonText, q.ownerId FROM (" + UNION + ") q WHERE 1 = 1 " + FILTER
            + " ORDER BY q.submittedAt ASC, q.id ASC LIMIT #{limit} OFFSET #{offset}</script>")
    List<AdminReviewItem> listReviews(@Param("targetTypes") List<String> targetTypes,
                                      @Param("reviewStatus") String reviewStatus, @Param("id") String id,
                                      @Param("offset") int offset, @Param("limit") int limit);

    @Select("<script>SELECT COUNT(*) FROM (" + UNION + ") q WHERE 1 = 1 " + FILTER + "</script>")
    int countReviews(@Param("targetTypes") List<String> targetTypes,
                     @Param("reviewStatus") String reviewStatus, @Param("id") String id);

    @Select("<script>SELECT q.id, q.targetType, q.targetId, q.reviewStatus, q.bizStatus, q.title, q.submittedAt, "
            + "q.reviewedAt, q.reasonCode, q.reasonText, q.ownerId FROM (" + UNION + ") q WHERE q.id = #{id}</script>")
    AdminReviewItem findById(@Param("id") String id);

    @Select("SELECT id, task_no AS taskNo, biz_type AS bizType, biz_id AS bizId, submitter_id AS submitterId, "
            + "status, assignee_admin_id AS assigneeAdminId, reason_code AS reasonCode, reason_text AS reasonText, "
            + "snapshot, reviewed_at AS reviewedAt, version FROM review_task WHERE id = #{id}")
    ReviewTaskRow findTask(@Param("id") long id);

    @Select("SELECT l.id AS logId, l.task_id AS taskId, l.action AS action, l.admin_id AS adminId, "
            + "a.login_name AS adminName, l.reason_code AS reasonCode, l.reason_text AS reasonText, "
            + "l.before_snapshot AS beforeSnapshot, l.after_snapshot AS afterSnapshot, l.created_at AS createdAt "
            + "FROM review_log l JOIN review_task t ON t.id = l.task_id LEFT JOIN admin_user a ON a.id = l.admin_id "
            + "WHERE t.biz_type = #{targetType} AND t.biz_id = #{bizId} ORDER BY l.id ASC")
    List<Map<String, Object>> listHistory(@Param("targetType") String targetType, @Param("bizId") long bizId);
}
