package com.ruoyi.zhishan.admin.mapper;

import com.ruoyi.zhishan.admin.AdminAuditLogRow;
import com.ruoyi.zhishan.admin.AdminRoleRow;
import com.ruoyi.zhishan.admin.AdminUserRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** M11 管理端底座 Mapper：admin_role / admin_user / admin_audit_log / admin_login_log。 */
@Mapper
public interface AdminMapper {

    String USER_COLS = "u.id, u.login_name AS loginName, u.password_hash AS passwordHash, u.display_name AS displayName, "
            + "u.role_id AS roleId, r.code AS roleCode, r.name AS roleName, r.permissions AS permissions, "
            + "u.status, u.failed_count AS failedCount, u.locked_until AS lockedUntil, u.last_login_at AS lastLoginAt, "
            + "u.created_at AS createdAt, u.updated_at AS updatedAt";

    String ROLE_COLS = "r.id, r.code, r.name, r.permissions, r.created_at AS createdAt, r.updated_at AS updatedAt";

    @Select("SELECT " + ROLE_COLS + " FROM admin_role r WHERE r.code = #{code}")
    AdminRoleRow findRoleByCode(String code);

    @Select("SELECT " + ROLE_COLS + " FROM admin_role r WHERE r.id = #{id}")
    AdminRoleRow findRoleById(long id);

    @Select("SELECT " + ROLE_COLS + " FROM admin_role r ORDER BY r.id ASC LIMIT #{limit} OFFSET #{offset}")
    List<AdminRoleRow> listRoles(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM admin_role")
    int countRoles();

    @Insert("INSERT INTO admin_role (code, name, permissions, created_at, updated_at) VALUES (#{code}, #{name}, #{permissions}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertRole(AdminRoleRow row);

    @Update("UPDATE admin_role SET permissions = #{permissions}, updated_at = #{now} WHERE id = #{id}")
    int updateRolePermissions(@Param("id") long id, @Param("permissions") String permissions, @Param("now") LocalDateTime now);

    @Select("SELECT " + USER_COLS + " FROM admin_user u JOIN admin_role r ON r.id = u.role_id WHERE u.login_name = #{loginName}")
    AdminUserRow findAdminByLogin(String loginName);

    @Select("SELECT " + USER_COLS + " FROM admin_user u JOIN admin_role r ON r.id = u.role_id WHERE u.id = #{id}")
    AdminUserRow findAdminById(long id);

    @Select("SELECT " + USER_COLS + " FROM admin_user u JOIN admin_role r ON r.id = u.role_id ORDER BY u.id ASC LIMIT #{limit} OFFSET #{offset}")
    List<AdminUserRow> listAdmins(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM admin_user")
    int countAdmins();

    @Insert("INSERT INTO admin_user (login_name, password_hash, display_name, role_id, status, failed_count, created_at, updated_at) "
            + "VALUES (#{loginName}, #{passwordHash}, #{displayName}, #{roleId}, #{status}, 0, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertAdmin(AdminUserRow row);

    @Update("UPDATE admin_user SET status = #{status}, updated_at = #{now} WHERE id = #{id}")
    int updateAdminStatus(@Param("id") long id, @Param("status") String status, @Param("now") LocalDateTime now);

    @Update("UPDATE admin_user SET failed_count = 0, locked_until = NULL, last_login_at = #{now}, updated_at = #{now} WHERE id = #{id}")
    int updateLoginSuccess(@Param("id") long id, @Param("now") LocalDateTime now);

    @Update("UPDATE admin_user SET failed_count = #{failedCount}, locked_until = #{lockedUntil}, updated_at = #{now} WHERE id = #{id}")
    int updateLoginFailure(@Param("id") long id, @Param("failedCount") int failedCount,
                           @Param("lockedUntil") LocalDateTime lockedUntil, @Param("now") LocalDateTime now);

    @Insert("INSERT INTO admin_audit_log (admin_id, admin_name, action, target_type, target_id, detail, trace_id, created_at) "
            + "VALUES (#{adminId}, #{adminName}, #{action}, #{targetType}, #{targetId}, #{detail}, #{traceId}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertAudit(AdminAuditLogRow row);

    @Select("<script>SELECT id, admin_id AS adminId, admin_name AS adminName, action, target_type AS targetType, "
            + "target_id AS targetId, detail, trace_id AS traceId, created_at AS createdAt FROM admin_audit_log WHERE 1=1 "
            + "<if test='action != null'> AND action = #{action}</if>"
            + "<if test='adminName != null'> AND admin_name = #{adminName}</if>"
            + " ORDER BY created_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}</script>")
    List<AdminAuditLogRow> listAudits(@Param("action") String action, @Param("adminName") String adminName,
                                      @Param("offset") int offset, @Param("limit") int limit);

    @Select("<script>SELECT COUNT(*) FROM admin_audit_log WHERE 1=1 "
            + "<if test='action != null'> AND action = #{action}</if>"
            + "<if test='adminName != null'> AND admin_name = #{adminName}</if></script>")
    int countAudits(@Param("action") String action, @Param("adminName") String adminName);

    @Insert("INSERT INTO admin_login_log (login_name, success, created_at) VALUES (#{loginName}, #{success}, #{now})")
    int insertLoginLog(@Param("loginName") String loginName, @Param("success") boolean success,
                       @Param("now") LocalDateTime now);
}