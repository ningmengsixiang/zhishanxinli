package com.ruoyi.zhishan.counselor.mapper;

import com.ruoyi.zhishan.counselor.CounselorAlbumRow;
import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.ResultMap;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** counselor_album 表 Mapper（S3 / TK-009；API-COUNSELOR-14）。 */
@Mapper
public interface CounselorAlbumMapper {

    @Select("SELECT * FROM counselor_album WHERE counselor_id = #{counselorId} ORDER BY sort_order ASC, id ASC")
    @Results(id = "albumRow", value = {
            @Result(column = "counselor_id", property = "counselorId"),
            @Result(column = "image_url", property = "imageUrl"),
            @Result(column = "sort_order", property = "sortOrder"),
            @Result(column = "is_cover", property = "isCover"),
            @Result(column = "created_at", property = "createdAt"),
            @Result(column = "updated_at", property = "updatedAt")
    })
    List<CounselorAlbumRow> findByCounselor(long counselorId);

    @Select("SELECT * FROM counselor_album WHERE id = #{id}")
    @ResultMap("albumRow")
    CounselorAlbumRow findById(long id);

    @Insert("INSERT INTO counselor_album (counselor_id, image_url, title, sort_order, is_cover, created_at, updated_at) "
            + "VALUES (#{counselorId}, #{imageUrl}, #{title}, #{sortOrder}, #{isCover}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(CounselorAlbumRow row);

    @Delete("DELETE FROM counselor_album WHERE id = #{id} AND counselor_id = #{counselorId}")
    int delete(@Param("id") long id, @Param("counselorId") long counselorId);

    @Update("UPDATE counselor_album SET sort_order = #{sortOrder}, updated_at = #{updatedAt} WHERE id = #{id}")
    int updateSort(@Param("id") long id, @Param("sortOrder") int sortOrder, @Param("updatedAt") Instant updatedAt);

    @Update("UPDATE counselor_album SET is_cover = CASE WHEN id = #{id} THEN 1 ELSE 0 END, updated_at = #{updatedAt} "
            + "WHERE counselor_id = #{counselorId}")
    int setCover(@Param("counselorId") long counselorId, @Param("id") long id, @Param("updatedAt") Instant updatedAt);

    @Update("UPDATE counselor_album SET title = #{title}, updated_at = #{updatedAt} WHERE id = #{id}")
    int updateTitle(@Param("id") long id, @Param("title") String title, @Param("updatedAt") Instant updatedAt);

    @Select("SELECT COALESCE(MAX(sort_order), 0) FROM counselor_album WHERE counselor_id = #{counselorId}")
    int maxSort(long counselorId);
}