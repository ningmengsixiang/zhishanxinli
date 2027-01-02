package com.ruoyi.zhishan.catalog.mapper;

import com.ruoyi.zhishan.catalog.ProductRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** counselor_product 表 Mapper（TK-013 咨询商品管理 + 用户侧商品）。 */
@Mapper
public interface ProductMapper {

    String COLS = "id, counselor_id AS counselorId, category, title, topic_tags AS topicTags, description, "
            + "min_duration_min AS minDurationMin, modes, duration_options AS durationOptions, status, "
            + "audit_status AS auditStatus, reject_reason AS rejectReason, force_off_reason AS forceOffReason, "
            + "sort_order AS sortOrder, updated_at AS updatedAt, created_at AS createdAt";

    @Select("SELECT " + COLS + " FROM counselor_product WHERE id = #{id}")
    ProductRow findById(long id);

    @Select("SELECT " + COLS + " FROM counselor_product WHERE counselor_id = #{counselorId} ORDER BY sort_order ASC, id DESC")
    List<ProductRow> listByCounselor(long counselorId);

    @Select("SELECT " + COLS + " FROM counselor_product WHERE counselor_id = #{counselorId} AND status = 'ON_SALE' ORDER BY sort_order ASC, id ASC")
    List<ProductRow> listOnSaleByCounselor(long counselorId);

    @Insert("INSERT INTO counselor_product (counselor_id, category, title, topic_tags, description, min_duration_min, "
            + "modes, duration_options, status, audit_status, sort_order, updated_at, created_at) "
            + "VALUES (#{counselorId}, #{category}, #{title}, #{topicTags}, #{description}, #{minDurationMin}, "
            + "#{modes}, #{durationOptions}, #{status}, #{auditStatus}, #{sortOrder}, #{updatedAt}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ProductRow row);

    @Update("UPDATE counselor_product SET category = #{category}, title = #{title}, topic_tags = #{topicTags}, "
            + "description = #{description}, min_duration_min = #{minDurationMin}, modes = #{modes}, "
            + "duration_options = #{durationOptions}, updated_at = #{updatedAt} "
            + "WHERE id = #{id} AND counselor_id = #{counselorId}")
    int updateContent(ProductRow row);

    @Update("UPDATE counselor_product SET sort_order = #{sortOrder}, updated_at = #{updatedAt} "
            + "WHERE id = #{id} AND counselor_id = #{counselorId}")
    int updateSort(@Param("id") long id, @Param("counselorId") long counselorId,
                   @Param("sortOrder") int sortOrder, @Param("updatedAt") java.time.LocalDateTime updatedAt);

    /** 提交审核 / 重新上架：DRAFT、OFF_SHELF、REJECTED → PENDING_REVIEW。 */
    @Update("UPDATE counselor_product SET status = 'PENDING_REVIEW', audit_status = 'PENDING', reject_reason = NULL, "
            + "force_off_reason = NULL, updated_at = #{updatedAt} "
            + "WHERE id = #{id} AND counselor_id = #{counselorId} AND status IN ('DRAFT', 'OFF_SHELF', 'REJECTED')")
    int submitForReview(@Param("id") long id, @Param("counselorId") long counselorId,
                        @Param("updatedAt") LocalDateTime updatedAt);

    @Update("UPDATE counselor_product SET status = 'ON_SALE', audit_status = 'APPROVED', reject_reason = NULL, "
            + "updated_at = #{updatedAt} WHERE id = #{id} AND status = 'PENDING_REVIEW'")
    int approve(@Param("id") long id, @Param("updatedAt") LocalDateTime updatedAt);

    @Update("UPDATE counselor_product SET status = 'REJECTED', audit_status = 'REJECTED', reject_reason = #{reason}, "
            + "updated_at = #{updatedAt} WHERE id = #{id} AND status = 'PENDING_REVIEW'")
    int reject(@Param("id") long id, @Param("reason") String reason, @Param("updatedAt") LocalDateTime updatedAt);

    /** 咨询师自主下架：ON_SALE → OFF_SHELF。 */
    @Update("UPDATE counselor_product SET status = 'OFF_SHELF', updated_at = #{updatedAt} "
            + "WHERE id = #{id} AND counselor_id = #{counselorId} AND status = 'ON_SALE'")
    int offShelf(@Param("id") long id, @Param("counselorId") long counselorId,
                 @Param("updatedAt") LocalDateTime updatedAt);

    /** 平台强制下架：ON_SALE → OFF_SHELF（记录原因）。 */
    @Update("UPDATE counselor_product SET status = 'OFF_SHELF', force_off_reason = #{reason}, updated_at = #{updatedAt} "
            + "WHERE id = #{id} AND status = 'ON_SALE'")
    int forceOffShelf(@Param("id") long id, @Param("reason") String reason, @Param("updatedAt") LocalDateTime updatedAt);
}