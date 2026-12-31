package com.ruoyi.zhishan.listen.mapper;

import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.listen.DispatchRecordRow;
import com.ruoyi.zhishan.listen.ListeningPackageRow;
import com.ruoyi.zhishan.listen.ListeningQuery;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.ResultMap;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** M6 倾听：listening_package / dispatch_record 与倾诉师目录查询（TK-032 ~ TK-035）。 */
@Mapper
public interface ListenMapper {

    /** 倾诉师可见口径：账号 ACTIVE、姓名非空、倾听开关开启、工作状态 ONLINE/BUSY、REAL_NAME 与 LISTENER 均审核通过。 */
    String LISTEN_VISIBLE = " c.account_status = 'ACTIVE' AND c.name IS NOT NULL AND c.name != '' "
            + "AND COALESCE(c.switch_listen, 'false') IN ('true', '1', 'ON') "
            + "AND c.work_status IN ('ONLINE', 'BUSY') "
            + "AND EXISTS (SELECT 1 FROM counselor_cert cc WHERE cc.counselor_id = c.id AND cc.status = 'APPROVED' AND cc.type = 'REAL_NAME') "
            + "AND EXISTS (SELECT 1 FROM counselor_cert cc WHERE cc.counselor_id = c.id AND cc.status = 'APPROVED' AND cc.type = 'LISTENER') ";

    String MIN_PRICE = " (SELECT MIN(p.price_cent) FROM listening_package p WHERE p.counselor_id = c.id AND p.status = 'ON_SALE') ";

    String LISTEN_WHERE = " FROM counselor c <where> " + LISTEN_VISIBLE
            + " <if test=\"q.gender != null and q.gender != ''\"> AND c.gender = #{q.gender} </if>"
            + " <if test=\"q.ageRange != null and q.ageRange != ''\"> AND c.age_range = #{q.ageRange} </if>"
            + " <if test=\"q.specialties != null and q.specialties.size() > 0\"> AND ( "
            + " <foreach collection=\"q.specialties\" item=\"sp\" separator=\" OR \"> "
            + " JSON_CONTAINS(COALESCE(c.specialties, JSON_ARRAY()), JSON_QUOTE(#{sp})) "
            + " </foreach> ) </if>"
            + " </where> ";

    @Select("<script>SELECT c.* " + LISTEN_WHERE
            + " ORDER BY "
            + " <choose>"
            + " <when test=\"q.sort == 'PRICE_ASC'\">" + MIN_PRICE + " ASC, c.id ASC</when>"
            + " <when test=\"q.sort == 'PRICE_DESC'\">" + MIN_PRICE + " DESC, c.id ASC</when>"
            + " <when test=\"q.sort == 'RATING_DESC'\">CAST(COALESCE(c.rating, '0') AS DECIMAL(6,2)) DESC, c.id ASC</when>"
            + " <otherwise>CASE WHEN c.work_status = 'ONLINE' THEN 0 ELSE 1 END ASC, "
            + " CAST(COALESCE(c.rating, '0') AS DECIMAL(6,2)) DESC, "
            + " CAST(COALESCE(c.service_count, '0') AS UNSIGNED) DESC, c.id ASC</otherwise>"
            + " </choose>"
            + " LIMIT #{q.limit} OFFSET #{q.offset}</script>")
    @Results(id = "listenCounselorRow", value = {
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
            @Result(column = "audit_badge_year", property = "auditBadgeYear"),
            @Result(column = "rating", property = "rating"),
            @Result(column = "service_count", property = "serviceCount"),
            @Result(column = "tags", property = "tags"),
            @Result(column = "work_status", property = "workStatus"),
            @Result(column = "account_status", property = "accountStatus"),
            @Result(column = "switch_listen", property = "switchListen"),
            @Result(column = "presale_enabled", property = "presaleEnabled"),
            @Result(column = "title_tags", property = "titleTags"),
            @Result(column = "specialties", property = "specialties")
    })
    List<CounselorRow> searchListeningCounselors(@Param("q") ListeningQuery q);

    @Select("<script>SELECT COUNT(*) " + LISTEN_WHERE + "</script>")
    long countListeningCounselors(@Param("q") ListeningQuery q);

    @Select("SELECT c.* FROM counselor c WHERE c.id = #{id} AND " + LISTEN_VISIBLE)
    @ResultMap("listenCounselorRow")
    CounselorRow findListeningCounselor(long id);

    // ------------------------------------------------------------------ listening_package

    @Select("SELECT id, counselor_id, name, price_cent, duration_min, is_welfare, status FROM listening_package "
            + "WHERE counselor_id = #{counselorId} AND status = 'ON_SALE' ORDER BY price_cent ASC, id ASC")
    @Results(id = "listeningPackageRow", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "counselor_id", property = "counselorId"),
            @Result(column = "name", property = "name"),
            @Result(column = "price_cent", property = "priceCent"),
            @Result(column = "duration_min", property = "durationMin"),
            @Result(column = "is_welfare", property = "isWelfare"),
            @Result(column = "status", property = "status")})
    List<ListeningPackageRow> listOnSalePackages(long counselorId);

    @Select("SELECT id, counselor_id, name, price_cent, duration_min, is_welfare, status FROM listening_package WHERE id = #{id}")
    @ResultMap("listeningPackageRow")
    ListeningPackageRow findPackageById(long id);

    @Insert("INSERT INTO listening_package (counselor_id, name, price_cent, duration_min, is_welfare, status) "
            + "VALUES (#{counselorId}, #{name}, #{priceCent}, #{durationMin}, #{isWelfare}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertPackage(ListeningPackageRow row);

    @Select("SELECT id, counselor_id, name, price_cent, duration_min, is_welfare, status FROM listening_package "
            + "WHERE counselor_id = #{counselorId} ORDER BY CASE WHEN status = 'ON_SALE' THEN 0 ELSE 1 END, price_cent ASC, id ASC")
    @ResultMap("listeningPackageRow")
    List<ListeningPackageRow> listPackagesByCounselor(long counselorId);

    @Update("UPDATE listening_package SET name = #{name}, price_cent = #{priceCent}, duration_min = #{durationMin}, "
            + "is_welfare = #{isWelfare}, status = #{status} WHERE id = #{id} AND counselor_id = #{counselorId}")
    int updatePackage(ListeningPackageRow row);

    @Update("UPDATE listening_package SET status = #{status} WHERE id = #{id}")
    int updatePackageStatus(@Param("id") long id, @Param("status") String status);

    @Select("<script>SELECT p.id AS id, p.counselor_id AS counselorId, c.name AS counselorName, p.name AS name, "
            + "p.price_cent AS priceCent, p.duration_min AS durationMin, p.is_welfare AS isWelfare, p.status AS status "
            + "FROM listening_package p LEFT JOIN counselor c ON c.id = p.counselor_id "
            + "<where><if test=\"kw != null\"> (p.name LIKE #{kw} OR c.name LIKE #{kw}) </if>"
            + "<if test=\"st != null\"> AND p.status = #{st} </if></where> "
            + "ORDER BY p.id DESC LIMIT #{limit} OFFSET #{offset}</script>")
    List<java.util.Map<String, Object>> adminListPackages(@Param("kw") String kw, @Param("st") String st,
                                                          @Param("offset") int offset, @Param("limit") int limit);

    @Select("<script>SELECT COUNT(*) FROM listening_package p LEFT JOIN counselor c ON c.id = p.counselor_id "
            + "<where><if test=\"kw != null\"> (p.name LIKE #{kw} OR c.name LIKE #{kw}) </if>"
            + "<if test=\"st != null\"> AND p.status = #{st} </if></where></script>")
    long adminCountPackages(@Param("kw") String kw, @Param("st") String st);

    // ------------------------------------------------------------------ dispatch_record

    @Insert("INSERT INTO dispatch_record (order_id, counselor_id, status, timeout_at, accepted_at, fail_reason, created_at) "
            + "VALUES (#{orderId}, #{counselorId}, #{status}, #{timeoutAt}, #{acceptedAt}, #{failReason}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertDispatch(DispatchRecordRow row);

    @Select("SELECT id, order_id, counselor_id, status, timeout_at, accepted_at, fail_reason, created_at "
            + "FROM dispatch_record WHERE id = #{id}")
    @Results(id = "dispatchRecordRow", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "order_id", property = "orderId"),
            @Result(column = "counselor_id", property = "counselorId"),
            @Result(column = "status", property = "status"),
            @Result(column = "timeout_at", property = "timeoutAt"),
            @Result(column = "accepted_at", property = "acceptedAt"),
            @Result(column = "fail_reason", property = "failReason"),
            @Result(column = "created_at", property = "createdAt")})
    DispatchRecordRow findDispatchById(long id);

    @Select("SELECT id, order_id, counselor_id, status, timeout_at, accepted_at, fail_reason, created_at "
            + "FROM dispatch_record WHERE order_id = #{orderId} ORDER BY id DESC LIMIT 1")
    @ResultMap("dispatchRecordRow")
    DispatchRecordRow findLatestDispatchByOrder(long orderId);

    @Update("UPDATE dispatch_record SET status = 'ACCEPTED', accepted_at = #{acceptedAt} "
            + "WHERE id = #{id} AND status = 'WAITING'")
    int markDispatchAccepted(@Param("id") long id, @Param("acceptedAt") LocalDateTime acceptedAt);

    @Update("UPDATE dispatch_record SET status = 'FAILED_TIMEOUT', fail_reason = #{failReason} "
            + "WHERE id = #{id} AND status = 'WAITING'")
    int markDispatchTimeout(@Param("id") long id, @Param("failReason") String failReason);

    @Update("UPDATE dispatch_record SET status = 'CANCELED', fail_reason = #{failReason} "
            + "WHERE id = #{id} AND status = 'WAITING'")
    int markDispatchCanceled(@Param("id") long id, @Param("failReason") String failReason);

    @Select("<script>SELECT id, order_id, counselor_id, status, timeout_at, accepted_at, fail_reason, created_at "
            + "FROM dispatch_record WHERE counselor_id = #{counselorId} "
            + "<if test=\"status != null and status != ''\"> AND status = #{status} </if>"
            + " ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}</script>")
    @ResultMap("dispatchRecordRow")
    List<DispatchRecordRow> listDispatchesByCounselor(@Param("counselorId") long counselorId, @Param("status") String status,
                                                      @Param("offset") int offset, @Param("limit") int limit);

    @Select("<script>SELECT COUNT(*) FROM dispatch_record WHERE counselor_id = #{counselorId} "
            + "<if test=\"status != null and status != ''\"> AND status = #{status} </if></script>")
    long countDispatchesByCounselor(@Param("counselorId") long counselorId, @Param("status") String status);

    @Select("SELECT id FROM dispatch_record WHERE status = 'WAITING' AND timeout_at <= #{now} ORDER BY id ASC LIMIT #{limit}")
    List<Long> findWaitingTimeoutIds(@Param("now") LocalDateTime now, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM dispatch_record WHERE counselor_id = #{counselorId} AND status = #{status}")
    int countDispatchByCounselorAndStatus(@Param("counselorId") long counselorId, @Param("status") String status);

    @Select("SELECT COUNT(*) FROM service_order WHERE type = 'LISTENING' AND counselor_id = #{counselorId} "
            + "AND paid_amount_cent = 0 AND status = 'COMPLETED'")
    int countWelfareCompleted(long counselorId);
}