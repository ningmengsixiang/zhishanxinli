package com.ruoyi.zhishan.counselor.mapper;

import com.ruoyi.zhishan.counselor.CounselorRow;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.ResultMap;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** counselor 表 Mapper（S3：咨询师档案、工作状态三开关、聊天设置）。 */
@Mapper
public interface CounselorMapper {

    @Select("SELECT * FROM counselor WHERE id = #{id}")
    @Results(id = "counselorRow", value = {
            @Result(column = "user_id", property = "userId"),
            @Result(column = "age_range", property = "ageRange"),
            @Result(column = "years_exp", property = "yearsExp"),
            @Result(column = "audit_badge_year", property = "auditBadgeYear"),
            @Result(column = "service_count", property = "serviceCount"),
            @Result(column = "work_status", property = "workStatus"),
            @Result(column = "account_status", property = "accountStatus"),
            @Result(column = "switch_consult", property = "switchConsult"),
            @Result(column = "switch_listen", property = "switchListen"),
            @Result(column = "switch_dispatch", property = "switchDispatch"),
            @Result(column = "presale_enabled", property = "presaleEnabled"),
            @Result(column = "message_notify", property = "messageNotify"),
            @Result(column = "first_reply", property = "firstReply"),
            @Result(column = "offline_reply", property = "offlineReply"),
            @Result(column = "notify_show_detail", property = "notifyShowDetail"),
            @Result(column = "notify_visitor_remind", property = "notifyVisitorRemind"),
            @Result(column = "notify_sound", property = "notifySound"),
            @Result(column = "notify_vibrate", property = "notifyVibrate"),
            @Result(column = "title_tags", property = "titleTags"),
            @Result(column = "specialties", property = "specialties")
    })
    CounselorRow findById(long id);

    @Select("SELECT * FROM counselor WHERE user_id = #{userId} LIMIT 1")
    @ResultMap("counselorRow")
    CounselorRow findByUserId(long userId);

    @Insert("INSERT INTO counselor (user_id, name, avatar, gender, age_range, education, bio, city, work_status, account_status, "
            + "switch_consult, switch_listen, switch_dispatch, presale_enabled, message_notify, title_tags, specialties) "
            + "VALUES (#{userId}, #{name}, #{avatar}, #{gender}, #{ageRange}, #{education}, #{bio}, #{city}, #{workStatus}, #{accountStatus}, "
            + "#{switchConsult}, #{switchListen}, #{switchDispatch}, #{presaleEnabled}, #{messageNotify}, #{titleTags}, #{specialties})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(CounselorRow row);

    @Update("UPDATE counselor SET work_status = #{workStatus}, switch_consult = #{switchConsult}, "
            + "switch_listen = #{switchListen}, switch_dispatch = #{switchDispatch} WHERE id = #{id}")
    int updateWorkStatus(@Param("id") long id, @Param("workStatus") String workStatus,
                         @Param("switchConsult") String switchConsult, @Param("switchListen") String switchListen,
                         @Param("switchDispatch") String switchDispatch);

    @Update("UPDATE counselor SET presale_enabled = #{presaleEnabled}, message_notify = #{messageNotify}, "
            + "first_reply = #{firstReply}, offline_reply = #{offlineReply}, "
            + "notify_show_detail = #{notifyShowDetail}, notify_visitor_remind = #{notifyVisitorRemind}, "
            + "notify_sound = #{notifySound}, notify_vibrate = #{notifyVibrate} WHERE id = #{id}")
    int updateChatSettings(@Param("id") long id, @Param("presaleEnabled") String presaleEnabled,
                           @Param("messageNotify") String messageNotify,
                           @Param("firstReply") String firstReply, @Param("offlineReply") String offlineReply,
                           @Param("notifyShowDetail") String notifyShowDetail,
                           @Param("notifyVisitorRemind") String notifyVisitorRemind,
                           @Param("notifySound") String notifySound,
                           @Param("notifyVibrate") String notifyVibrate);

    @Update("UPDATE counselor SET name = #{name}, avatar = #{avatar}, bio = #{bio} WHERE id = #{id}")
    int updateBasics(@Param("id") long id, @Param("name") String name, @Param("avatar") String avatar,
                     @Param("bio") String bio);

    @Update("UPDATE counselor SET title_tags = #{titleTags} WHERE id = #{id}")
    int updateTitleTags(@Param("id") long id, @Param("titleTags") String titleTags);

    @Update("UPDATE counselor SET specialties = #{specialties} WHERE id = #{id}")
    int updateSpecialties(@Param("id") long id, @Param("specialties") String specialties);

    @Update("UPDATE counselor SET service_count = CAST(COALESCE(service_count, '0') AS UNSIGNED) + 1 WHERE id = #{id}")
    int incrementServiceCount(@Param("id") long id);

    @Update("UPDATE counselor SET name = #{name}, gender = #{gender}, age_range = #{ageRange}, education = #{education}, "
            + "city = #{city}, years_exp = #{yearsExp} WHERE id = #{id}")
    int updateProfileBasics(@Param("id") long id, @Param("name") String name, @Param("gender") String gender,
                            @Param("ageRange") String ageRange, @Param("education") String education,
                            @Param("city") String city, @Param("yearsExp") String yearsExp);
}