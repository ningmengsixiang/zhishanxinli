package com.ruoyi.zhishan.content.mapper;

import com.ruoyi.zhishan.content.ContentItemRow;
import com.ruoyi.zhishan.content.HomeSlotRow;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** M10 心理百科与首页运营位 Mapper：content_item / home_slot。 */
@Mapper
public interface ContentMapper {

    String CONTENT_COLS = "id, type, title, summary, cover_url AS coverUrl, body_url AS bodyUrl, "
            + "duration_min AS durationMin, category, status, sort, published_at AS publishedAt, "
            + "created_at AS createdAt, updated_at AS updatedAt";
    String SLOT_COLS = "id, slot_code AS slotCode, title, image_url AS imageUrl, link_type AS linkType, "
            + "link_value AS linkValue, start_at AS startAt, end_at AS endAt, status, sort, "
            + "created_at AS createdAt, updated_at AS updatedAt";

    @Select("<script>SELECT " + CONTENT_COLS + " FROM content_item WHERE status = 'PUBLISHED' "
            + "<if test='type != null'> AND type = #{type}</if>"
            + "<if test='category != null'> AND category = #{category}</if>"
            + " ORDER BY sort ASC, id ASC LIMIT #{limit} OFFSET #{offset}</script>")
    List<ContentItemRow> listPublishedContents(@Param("type") String type, @Param("category") String category,
                                               @Param("offset") int offset, @Param("limit") int limit);

    @Select("<script>SELECT COUNT(*) FROM content_item WHERE status = 'PUBLISHED' "
            + "<if test='type != null'> AND type = #{type}</if>"
            + "<if test='category != null'> AND category = #{category}</if></script>")
    int countPublishedContents(@Param("type") String type, @Param("category") String category);

    @Select("SELECT type, COUNT(*) AS cnt FROM content_item WHERE status = 'PUBLISHED' GROUP BY type")
    List<Map<String, Object>> countPublishedByType();

    @Select("SELECT category, COUNT(*) AS cnt FROM content_item WHERE status = 'PUBLISHED' AND category IS NOT NULL "
            + "GROUP BY category ORDER BY cnt DESC, category ASC")
    List<Map<String, Object>> countPublishedByCategory();

    @Select("SELECT " + SLOT_COLS + " FROM home_slot WHERE status = 'PUBLISHED' "
            + "AND (start_at IS NULL OR start_at <= #{now}) AND (end_at IS NULL OR end_at >= #{now}) "
            + "ORDER BY sort ASC, id ASC")
    List<HomeSlotRow> listActiveSlots(LocalDateTime now);

    @Select("SELECT " + SLOT_COLS + " FROM home_slot ORDER BY sort ASC, id ASC LIMIT #{limit} OFFSET #{offset}")
    List<HomeSlotRow> listAdminSlots(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM home_slot")
    int countSlots();

    @Select("SELECT " + SLOT_COLS + " FROM home_slot WHERE id = #{id}")
    HomeSlotRow findSlotById(long id);

    @Update("UPDATE home_slot SET title = #{title}, image_url = #{imageUrl}, link_type = #{linkType}, "
            + "link_value = #{linkValue}, start_at = #{startAt}, end_at = #{endAt}, status = #{status}, "
            + "sort = #{sort}, updated_at = #{now} WHERE id = #{id}")
    int updateSlot(@Param("id") long id, @Param("title") String title, @Param("imageUrl") String imageUrl,
                   @Param("linkType") String linkType, @Param("linkValue") String linkValue,
                   @Param("startAt") LocalDateTime startAt, @Param("endAt") LocalDateTime endAt,
                   @Param("status") String status, @Param("sort") int sort, @Param("now") LocalDateTime now);

    @Select("<script>SELECT " + CONTENT_COLS + " FROM content_item WHERE 1 = 1 "
            + "<if test='type != null'> AND type = #{type}</if>"
            + "<if test='status != null'> AND status = #{status}</if>"
            + " ORDER BY sort ASC, id ASC LIMIT #{limit} OFFSET #{offset}</script>")
    List<ContentItemRow> listAdminContents(@Param("type") String type, @Param("status") String status,
                                           @Param("offset") int offset, @Param("limit") int limit);

    @Select("<script>SELECT COUNT(*) FROM content_item WHERE 1 = 1 "
            + "<if test='type != null'> AND type = #{type}</if>"
            + "<if test='status != null'> AND status = #{status}</if></script>")
    int countAdminContents(@Param("type") String type, @Param("status") String status);

    @Select("SELECT " + CONTENT_COLS + " FROM content_item WHERE id = #{id}")
    ContentItemRow findContentById(long id);

    @Update("UPDATE content_item SET status = #{status}, published_at = CASE WHEN #{status} = 'PUBLISHED' "
            + "AND published_at IS NULL THEN #{now} ELSE published_at END, updated_at = #{now} WHERE id = #{id}")
    int updateContentStatus(@Param("id") long id, @Param("status") String status,
                            @Param("now") LocalDateTime now);
}