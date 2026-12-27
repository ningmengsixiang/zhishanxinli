package com.ruoyi.zhishan.catalog.mapper;

import com.ruoyi.zhishan.catalog.CatalogQuery;
import com.ruoyi.zhishan.catalog.CatalogRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 用户侧咨询师目录（TK-011 / TK-012）：列表筛选、搜索、关注、搜索历史。 */
@Mapper
public interface CatalogMapper {

    String COLS = "c.id AS id, c.user_id AS userId, c.name AS name, c.avatar AS avatar, c.bio AS bio, "
            + "c.city AS city, c.district AS district, c.years_exp AS yearsExp, c.audit_badge_year AS auditBadgeYear, "
            + "c.rating AS rating, c.service_count AS serviceCount, c.work_status AS workStatus, "
            + "c.presale_enabled AS presaleEnabled, c.title_tags AS titleTags, c.specialties AS specialties, c.tags AS tags";

    /** 可见口径：账号正常 + 已通过实名认证 + 已通过至少一项职业认证（与 CounselorCertificationService.canReceiveDispatch 一致）。 */
    String VISIBLE = " c.account_status = 'ACTIVE' AND c.name IS NOT NULL AND c.name &lt;&gt; '' "
            + " AND EXISTS (SELECT 1 FROM counselor_cert cc WHERE cc.counselor_id = c.id AND cc.status = 'APPROVED' AND cc.type = 'REAL_NAME') "
            + " AND EXISTS (SELECT 1 FROM counselor_cert cc WHERE cc.counselor_id = c.id AND cc.status = 'APPROVED' AND cc.type &lt;&gt; 'REAL_NAME') ";

    String FILTERS = "<if test=\"category != null\"> AND JSON_CONTAINS(COALESCE(c.specialties, JSON_ARRAY()), JSON_QUOTE(#{category})) </if>"
            + "<if test=\"city != null\"> AND (c.city = #{city} OR c.district = #{city} OR c.city LIKE CONCAT(#{city}, '%')) </if>"
            + "<if test=\"mode != null\"> AND EXISTS (SELECT 1 FROM counselor_product p WHERE p.counselor_id = c.id AND p.status = 'ON_SALE' "
            + " AND JSON_CONTAINS(COALESCE(p.modes, JSON_ARRAY()), JSON_OBJECT('mode', #{mode}))) </if>"
            + "<if test=\"keyword != null\"> AND (c.name LIKE CONCAT('%', #{keyword}, '%') "
            + " OR COALESCE(CAST(c.specialties AS CHAR), '') LIKE CONCAT('%', #{keyword}, '%') "
            + " OR COALESCE(CAST(c.tags AS CHAR), '') LIKE CONCAT('%', #{keyword}, '%') "
            + " OR COALESCE(c.bio, '') LIKE CONCAT('%', #{keyword}, '%')) </if>"
            + "<if test=\"quickTag == 'NOW_AVAILABLE'\"> AND EXISTS (SELECT 1 FROM schedule_slot s WHERE s.counselor_id = c.id AND s.status = 'AVAILABLE' "
            + " AND s.start_at &gt;= #{now} AND s.start_at &lt;= #{nowPlus2h}) </if>"
            + "<if test=\"quickTag == 'TODAY_AVAILABLE'\"> AND EXISTS (SELECT 1 FROM schedule_slot s WHERE s.counselor_id = c.id AND s.status = 'AVAILABLE' "
            + " AND s.start_at &gt;= #{now} AND s.start_at &lt; #{todayEnd}) </if>"
            + "<if test=\"quickTag == 'PSYCHIATRIST'\"> AND EXISTS (SELECT 1 FROM counselor_cert cc WHERE cc.counselor_id = c.id "
            + " AND cc.status = 'APPROVED' AND cc.type = 'PSYCHIATRIST') </if>"
            + "<if test=\"quickTag == 'OVERSEAS'\"> AND COALESCE(CAST(c.tags AS CHAR), '') LIKE '%海外专家%' </if>";

    String MIN_PRICE = "(SELECT MIN(CAST(jt.price_cent AS SIGNED)) FROM counselor_product p, "
            + "JSON_TABLE(COALESCE(p.modes, JSON_ARRAY()), '$[*]' COLUMNS(price_cent BIGINT PATH '$.price_cent')) jt "
            + "WHERE p.counselor_id = c.id AND p.status = 'ON_SALE')";

    String ORDER = "<choose>"
            + "<when test=\"sort == 'PRICE_ASC'\"> ORDER BY " + MIN_PRICE + " ASC, c.id ASC </when>"
            + "<when test=\"sort == 'PRICE_DESC'\"> ORDER BY " + MIN_PRICE + " DESC, c.id ASC </when>"
            + "<when test=\"sort == 'RATING_DESC'\"> ORDER BY CAST(COALESCE(c.rating, '0') AS DECIMAL(6,2)) DESC, c.id ASC </when>"
            + "<when test=\"sort == 'EXPERIENCE_DESC'\"> ORDER BY CAST(REGEXP_REPLACE(COALESCE(c.years_exp, '0'), '[^0-9]', '') AS UNSIGNED) DESC, c.id ASC </when>"
            + "<otherwise> ORDER BY CAST(COALESCE(c.rating, '0') AS DECIMAL(6,2)) DESC, "
            + "CAST(COALESCE(c.service_count, '0') AS UNSIGNED) DESC, c.id ASC </otherwise>"
            + "</choose>";

    @Select("<script>SELECT " + COLS + " FROM counselor c WHERE " + VISIBLE + FILTERS + ORDER
            + " LIMIT #{limit} OFFSET #{offset}</script>")
    List<CatalogRow> searchCounselors(CatalogQuery q);

    @Select("<script>SELECT COUNT(*) FROM counselor c WHERE " + VISIBLE + FILTERS + "</script>")
    long countCounselors(CatalogQuery q);

    @Select("<script>SELECT " + COLS + " FROM counselor c WHERE c.id = #{id} AND " + VISIBLE + "</script>")
    CatalogRow findVisibleCounselor(long id);

    @Select("SELECT type FROM counselor_cert WHERE counselor_id = #{counselorId} AND status = 'APPROVED'")
    List<String> approvedCertTypes(long counselorId);

    @Insert("INSERT IGNORE INTO counselor_follow (user_id, counselor_id, created_at) VALUES (#{userId}, #{counselorId}, #{createdAt})")
    int insertFollow(@Param("userId") long userId, @Param("counselorId") long counselorId,
                     @Param("createdAt") LocalDateTime createdAt);

    @Update("DELETE FROM counselor_follow WHERE user_id = #{userId} AND counselor_id = #{counselorId}")
    int deleteFollow(@Param("userId") long userId, @Param("counselorId") long counselorId);

    @Select("SELECT COUNT(*) FROM counselor_follow WHERE user_id = #{userId} AND counselor_id = #{counselorId}")
    int existsFollow(@Param("userId") long userId, @Param("counselorId") long counselorId);

    @Select("<script>SELECT counselor_id FROM counselor_follow WHERE user_id = #{userId} AND counselor_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<Long> followedIds(@Param("userId") long userId, @Param("ids") List<Long> ids);

    @Select("SELECT COUNT(*) FROM counselor_follow WHERE counselor_id = #{counselorId}")
    int countFollowers(long counselorId);

    @Insert("INSERT INTO search_history (user_id, keyword, created_at) VALUES (#{userId}, #{keyword}, #{createdAt})")
    int insertSearchHistory(@Param("userId") long userId, @Param("keyword") String keyword,
                            @Param("createdAt") LocalDateTime createdAt);

    @Select("SELECT keyword FROM search_history WHERE user_id = #{userId} ORDER BY id DESC LIMIT #{limit}")
    List<String> recentKeywords(@Param("userId") long userId, @Param("limit") int limit);

    @Update("DELETE FROM search_history WHERE user_id = #{userId}")
    int clearSearchHistory(long userId);

    @Select("SELECT keyword FROM search_history GROUP BY keyword ORDER BY COUNT(*) DESC, MAX(id) DESC LIMIT #{limit}")
    List<String> hotKeywords(@Param("limit") int limit);

    @Select("SELECT id, image_url AS imageUrl, title, sort_order AS sortOrder, is_cover AS isCover "
            + "FROM counselor_album WHERE counselor_id = #{counselorId} ORDER BY sort_order ASC, id ASC")
    List<java.util.Map<String, Object>> listAlbums(long counselorId);
}