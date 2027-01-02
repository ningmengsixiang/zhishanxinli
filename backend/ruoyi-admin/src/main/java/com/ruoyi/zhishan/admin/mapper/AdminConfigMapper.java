package com.ruoyi.zhishan.admin.mapper;

import com.ruoyi.zhishan.admin.AdminConfigItemRow;
import com.ruoyi.zhishan.admin.AdminConfigVersionRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * M11-TK049 系统配置 Mapper（API-ADMIN-28~29）：
 * config_item 当前生效配置、config_version 只追加版本历史（草稿 / 发布 / 待复核 / 驳回 / 回滚）。
 */
@Mapper
public interface AdminConfigMapper {

    String ITEM_COLS = "id, config_key AS configKey, config_group AS configGroup, config_name AS configName, "
            + "`value` AS value, default_value AS defaultValue, value_type AS valueType, need_review AS needReview, "
            + "scope, current_version AS currentVersion, updated_by AS updatedBy, updated_by_name AS updatedByName, "
            + "published_at AS publishedAt, created_at AS createdAt, updated_at AS updatedAt";

    String VERSION_COLS = "id, config_key AS configKey, version_no AS versionNo, `value` AS value, status, "
            + "approval_status AS approvalStatus, submitted_by AS submittedBy, submitted_by_name AS submittedByName, "
            + "submitted_at AS submittedAt, reviewed_by AS reviewedBy, reviewed_by_name AS reviewedByName, "
            + "reviewed_at AS reviewedAt, review_note AS reviewNote, published_by AS publishedBy, "
            + "published_by_name AS publishedByName, published_at AS publishedAt, change_reason AS changeReason, "
            + "rollback_from_version AS rollbackFromVersion, created_at AS createdAt";

    @Select("SELECT " + ITEM_COLS + " FROM config_item ORDER BY id ASC")
    List<AdminConfigItemRow> listConfigs();

    @Select("SELECT " + ITEM_COLS + " FROM config_item WHERE id = #{id}")
    AdminConfigItemRow findConfigById(long id);

    @Select("SELECT " + ITEM_COLS + " FROM config_item WHERE config_key = #{configKey}")
    AdminConfigItemRow findConfigByKey(String configKey);

    /** 写路径串行化：同一配置项的版本号分配在事务内加行锁。 */
    @Select("SELECT id FROM config_item WHERE config_key = #{configKey} FOR UPDATE")
    Long lockConfigByKey(String configKey);

    @Select("SELECT " + VERSION_COLS + " FROM config_version ORDER BY config_key ASC, version_no DESC")
    List<AdminConfigVersionRow> listAllVersions();

    @Select("SELECT " + VERSION_COLS + " FROM config_version WHERE config_key = #{configKey} ORDER BY version_no DESC")
    List<AdminConfigVersionRow> listVersions(String configKey);

    @Select("SELECT " + VERSION_COLS + " FROM config_version WHERE id = #{id}")
    AdminConfigVersionRow findVersionById(long id);

    @Select("SELECT " + VERSION_COLS + " FROM config_version WHERE config_key = #{configKey} AND version_no = #{versionNo}")
    AdminConfigVersionRow findVersionByKeyAndNo(@Param("configKey") String configKey, @Param("versionNo") int versionNo);

    @Select("SELECT COALESCE(MAX(version_no), 0) FROM config_version WHERE config_key = #{configKey}")
    int findMaxVersionNo(String configKey);

    @Insert("INSERT INTO config_version (config_key, version_no, `value`, status, approval_status, "
            + "submitted_by, submitted_by_name, submitted_at, reviewed_by, reviewed_by_name, reviewed_at, review_note, "
            + "published_by, published_by_name, published_at, change_reason, rollback_from_version, created_at) VALUES ("
            + "#{configKey}, #{versionNo}, #{value}, #{status}, #{approvalStatus}, "
            + "#{submittedBy}, #{submittedByName}, #{submittedAt}, #{reviewedBy}, #{reviewedByName}, #{reviewedAt}, #{reviewNote}, "
            + "#{publishedBy}, #{publishedByName}, #{publishedAt}, #{changeReason}, #{rollbackFromVersion}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertVersion(AdminConfigVersionRow row);

    @Update("UPDATE config_version SET `value` = #{value}, status = #{status}, approval_status = #{approvalStatus}, "
            + "submitted_by = #{submittedBy}, submitted_by_name = #{submittedByName}, submitted_at = #{submittedAt}, "
            + "reviewed_by = #{reviewedBy}, reviewed_by_name = #{reviewedByName}, reviewed_at = #{reviewedAt}, "
            + "review_note = #{reviewNote}, published_by = #{publishedBy}, published_by_name = #{publishedByName}, "
            + "published_at = #{publishedAt}, change_reason = #{changeReason}, rollback_from_version = #{rollbackFromVersion} "
            + "WHERE id = #{id}")
    int updateVersion(AdminConfigVersionRow row);

    @Update("UPDATE config_version SET status = 'ROLLED_BACK' WHERE id = #{id} AND status = 'PUBLISHED'")
    int markVersionRolledBack(long id);

    @Update("UPDATE config_item SET `value` = #{value}, current_version = #{versionNo}, updated_by = #{updatedBy}, "
            + "updated_by_name = #{updatedByName}, published_at = #{publishedAt}, updated_at = #{updatedAt} "
            + "WHERE config_key = #{configKey}")
    int updateConfigPublished(@Param("configKey") String configKey, @Param("value") String value,
                              @Param("versionNo") int versionNo, @Param("updatedBy") Long updatedBy,
                              @Param("updatedByName") String updatedByName, @Param("publishedAt") LocalDateTime publishedAt,
                              @Param("updatedAt") LocalDateTime updatedAt);
}