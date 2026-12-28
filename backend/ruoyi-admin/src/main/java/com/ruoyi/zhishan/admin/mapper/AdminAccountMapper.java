package com.ruoyi.zhishan.admin.mapper;

import com.ruoyi.zhishan.admin.AdminAppUserRow;
import com.ruoyi.zhishan.counselor.CounselorRow;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** M11-TK043 用户与咨询师管理只读/状态更新查询（API-ADMIN-04~08）。 */
@Mapper
public interface AdminAccountMapper {

    // ------------------------------------------------------------ 用户管理

    @Select("<script>SELECT u.id, u.phone_cipher, u.nickname, u.avatar, u.gender, u.age_range, u.city, u.status, "
            + "u.frozen_reason, u.last_login_at, (SELECT MIN(l.created_at) FROM user_login_log l WHERE l.user_id = u.id) AS registered_at "
            + "FROM `user` u WHERE 1 = 1 "
            + "<if test='keyword != null'> AND (u.nickname LIKE CONCAT('%', #{keyword}, '%') OR CAST(u.id AS CHAR) LIKE CONCAT('%', #{keyword}, '%') OR u.city LIKE CONCAT('%', #{keyword}, '%'))</if>"
            + "<if test='status != null'> AND u.status = #{status}</if>"
            + " ORDER BY u.id DESC</script>")
    @Results(id = "adminUserRow", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "phone_cipher", property = "phoneCipher"),
            @Result(column = "nickname", property = "nickname"),
            @Result(column = "avatar", property = "avatar"),
            @Result(column = "gender", property = "gender"),
            @Result(column = "age_range", property = "ageRange"),
            @Result(column = "city", property = "city"),
            @Result(column = "status", property = "status"),
            @Result(column = "frozen_reason", property = "frozenReason"),
            @Result(column = "last_login_at", property = "lastLoginAt"),
            @Result(column = "registered_at", property = "registeredAt")})
    List<AdminAppUserRow> listUsers(@Param("keyword") String keyword, @Param("status") String status);

    @Select("SELECT u.id, u.phone_cipher, u.nickname, u.avatar, u.gender, u.age_range, u.city, u.status, "
            + "u.frozen_reason, u.last_login_at, (SELECT MIN(l.created_at) FROM user_login_log l WHERE l.user_id = u.id) AS registered_at "
            + "FROM `user` u WHERE u.id = #{id}")
    @Results(id = "adminUserById", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "phone_cipher", property = "phoneCipher"),
            @Result(column = "nickname", property = "nickname"),
            @Result(column = "avatar", property = "avatar"),
            @Result(column = "gender", property = "gender"),
            @Result(column = "age_range", property = "ageRange"),
            @Result(column = "city", property = "city"),
            @Result(column = "status", property = "status"),
            @Result(column = "frozen_reason", property = "frozenReason"),
            @Result(column = "last_login_at", property = "lastLoginAt"),
            @Result(column = "registered_at", property = "registeredAt")})
    AdminAppUserRow findUserById(@Param("id") long id);

    @Update("UPDATE `user` SET status = #{status}, frozen_reason = #{frozenReason} WHERE id = #{id}")
    int updateUserStatus(@Param("id") long id, @Param("status") String status, @Param("frozenReason") String frozenReason);

    @Select("SELECT id AS orderId, order_no AS orderNo, type, status, paid_amount_cent AS paidAmountCent, "
            + "created_at AS createdAt FROM service_order WHERE user_id = #{userId} ORDER BY created_at DESC, id DESC LIMIT 20")
    List<Map<String, Object>> listOrdersByUser(@Param("userId") long userId);

    @Select("SELECT COUNT(*) FROM service_order WHERE user_id = #{userId}")
    int countOrdersByUser(@Param("userId") long userId);

    @Select("SELECT id AS assessmentOrderId, order_no AS orderNo, assessment_id AS assessmentId, status, "
            + "progress, amount_cent AS amountCent, paid_at AS paidAt, submitted_at AS submittedAt, created_at AS createdAt "
            + "FROM assessment_order WHERE user_id = #{userId} ORDER BY created_at DESC, id DESC LIMIT 20")
    List<Map<String, Object>> listAssessmentsByUser(@Param("userId") long userId);

    @Select("SELECT COUNT(*) FROM assessment_order WHERE user_id = #{userId}")
    int countAssessmentsByUser(@Param("userId") long userId);

    @Select("SELECT id AS evaluationId, order_id AS orderId, counselor_id AS counselorId, rating, content, "
            + "created_at AS createdAt FROM evaluation WHERE user_id = #{userId} ORDER BY created_at DESC, id DESC LIMIT 20")
    List<Map<String, Object>> listEvaluationsByUser(@Param("userId") long userId);

    @Select("SELECT COUNT(*) FROM evaluation WHERE user_id = #{userId}")
    int countEvaluationsByUser(@Param("userId") long userId);

    @Select("SELECT id AS logId, login_type AS loginType, ip, ua, result, reason, created_at AS createdAt "
            + "FROM user_login_log WHERE user_id = #{userId} ORDER BY created_at DESC, id DESC LIMIT 20")
    List<Map<String, Object>> listLoginLogsByUser(@Param("userId") long userId);

    // ------------------------------------------------------------ 咨询师管理

    String COUNSELOR_COLS = "c.id, c.user_id, c.name, c.avatar, c.gender, c.age_range, c.education, c.bio, c.city, "
            + "c.years_exp, c.rating, c.service_count, c.work_status, c.account_status, c.title_tags, c.specialties, "
            + "c.switch_consult, c.switch_listen, c.switch_dispatch";

    @Select("<script>SELECT " + COUNSELOR_COLS + " FROM counselor c WHERE 1 = 1 "
            + "<if test='certType != null'> AND EXISTS (SELECT 1 FROM counselor_cert cc WHERE cc.counselor_id = c.id AND cc.type = #{certType} AND cc.status = 'APPROVED')</if>"
            + "<if test='accountStatus != null'> AND c.account_status = #{accountStatus}</if>"
            + " ORDER BY c.id DESC LIMIT #{limit} OFFSET #{offset}</script>")
    @Results(id = "adminCounselorRow", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "user_id", property = "userId"),
            @Result(column = "name", property = "name"),
            @Result(column = "avatar", property = "avatar"),
            @Result(column = "gender", property = "gender"),
            @Result(column = "age_range", property = "ageRange"),
            @Result(column = "education", property = "education"),
            @Result(column = "bio", property = "bio"),
            @Result(column = "city", property = "city"),
            @Result(column = "years_exp", property = "yearsExp"),
            @Result(column = "rating", property = "rating"),
            @Result(column = "service_count", property = "serviceCount"),
            @Result(column = "work_status", property = "workStatus"),
            @Result(column = "account_status", property = "accountStatus"),
            @Result(column = "title_tags", property = "titleTags"),
            @Result(column = "specialties", property = "specialties"),
            @Result(column = "switch_consult", property = "switchConsult"),
            @Result(column = "switch_listen", property = "switchListen"),
            @Result(column = "switch_dispatch", property = "switchDispatch")})
    List<CounselorRow> listCounselors(@Param("certType") String certType, @Param("accountStatus") String accountStatus,
                                      @Param("offset") int offset, @Param("limit") int limit);

    @Select("<script>SELECT COUNT(*) FROM counselor c WHERE 1 = 1 "
            + "<if test='certType != null'> AND EXISTS (SELECT 1 FROM counselor_cert cc WHERE cc.counselor_id = c.id AND cc.type = #{certType} AND cc.status = 'APPROVED')</if>"
            + "<if test='accountStatus != null'> AND c.account_status = #{accountStatus}</if></script>")
    int countCounselors(@Param("certType") String certType, @Param("accountStatus") String accountStatus);

    @Select("SELECT " + COUNSELOR_COLS + " FROM counselor c WHERE c.id = #{id}")
    @Results(id = "adminCounselorById", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "user_id", property = "userId"),
            @Result(column = "name", property = "name"),
            @Result(column = "avatar", property = "avatar"),
            @Result(column = "gender", property = "gender"),
            @Result(column = "age_range", property = "ageRange"),
            @Result(column = "education", property = "education"),
            @Result(column = "bio", property = "bio"),
            @Result(column = "city", property = "city"),
            @Result(column = "years_exp", property = "yearsExp"),
            @Result(column = "rating", property = "rating"),
            @Result(column = "service_count", property = "serviceCount"),
            @Result(column = "work_status", property = "workStatus"),
            @Result(column = "account_status", property = "accountStatus"),
            @Result(column = "title_tags", property = "titleTags"),
            @Result(column = "specialties", property = "specialties"),
            @Result(column = "switch_consult", property = "switchConsult"),
            @Result(column = "switch_listen", property = "switchListen"),
            @Result(column = "switch_dispatch", property = "switchDispatch")})
    CounselorRow findCounselorById(@Param("id") long id);

    @Update("UPDATE counselor SET account_status = #{status} WHERE id = #{id}")
    int updateCounselorStatus(@Param("id") long id, @Param("status") String status);

    @Select("SELECT cc.type AS type, cc.status AS status FROM counselor_cert cc WHERE cc.counselor_id = #{counselorId} "
            + "AND cc.id = (SELECT MAX(c2.id) FROM counselor_cert c2 WHERE c2.counselor_id = cc.counselor_id AND c2.type = cc.type) "
            + "ORDER BY cc.type")
    List<Map<String, Object>> listCertBrief(@Param("counselorId") long counselorId);

    @Select("SELECT id AS certId, type AS certType, status, reject_reason AS rejectReason, reason_code AS reasonCode, "
            + "submitted_at AS submittedAt, reviewed_at AS reviewedAt, approved_at AS approvedAt, created_at AS createdAt "
            + "FROM counselor_cert WHERE counselor_id = #{counselorId} ORDER BY created_at DESC, id DESC")
    List<Map<String, Object>> listCerts(@Param("counselorId") long counselorId);

    @Select("SELECT id AS itemId, category, audit_status AS auditStatus, reject_reason AS rejectReason, "
            + "reason_code AS reasonCode, updated_at AS updatedAt, created_at AS createdAt "
            + "FROM counselor_profile_item WHERE counselor_id = #{counselorId} ORDER BY id DESC")
    List<Map<String, Object>> listProfileItems(@Param("counselorId") long counselorId);

    @Select("SELECT id AS productId, title, status, audit_status AS auditStatus, min_duration_min AS minDurationMin, "
            + "sort_order AS sortOrder, updated_at AS updatedAt FROM counselor_product "
            + "WHERE counselor_id = #{counselorId} ORDER BY id DESC")
    List<Map<String, Object>> listProducts(@Param("counselorId") long counselorId);

    @Select("SELECT COUNT(*) FROM service_order WHERE counselor_id = #{counselorId}")
    int countOrdersByCounselor(@Param("counselorId") long counselorId);

    @Select("SELECT id AS orderId, order_no AS orderNo, user_id AS userId, type, status, paid_amount_cent AS paidAmountCent, "
            + "created_at AS createdAt FROM service_order WHERE counselor_id = #{counselorId} ORDER BY created_at DESC, id DESC LIMIT 20")
    List<Map<String, Object>> listOrdersByCounselor(@Param("counselorId") long counselorId);

    @Select("SELECT COUNT(*) FROM evaluation WHERE counselor_id = #{counselorId}")
    int countEvaluationsByCounselor(@Param("counselorId") long counselorId);

    @Select("SELECT COALESCE(AVG(rating), 0) FROM evaluation WHERE counselor_id = #{counselorId}")
    double avgRatingByCounselor(@Param("counselorId") long counselorId);

    @Select("SELECT id AS evaluationId, order_id AS orderId, user_id AS userId, rating, content, created_at AS createdAt "
            + "FROM evaluation WHERE counselor_id = #{counselorId} ORDER BY created_at DESC, id DESC LIMIT 20")
    List<Map<String, Object>> listEvaluationsByCounselor(@Param("counselorId") long counselorId);

    @Select("SELECT platform_balance_cent AS platformBalanceCent, wechat_balance_cent AS wechatBalanceCent, "
            + "frozen_cent AS frozenCent, updated_at AS updatedAt FROM wallet_account WHERE counselor_id = #{counselorId} LIMIT 1")
    Map<String, Object> findWalletByCounselor(@Param("counselorId") long counselorId);
}
