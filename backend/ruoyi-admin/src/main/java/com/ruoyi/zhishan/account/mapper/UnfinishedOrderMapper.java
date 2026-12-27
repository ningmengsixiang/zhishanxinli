package com.ruoyi.zhishan.account.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 注销前置校验：统计用户名下未完成订单（TC-005；status 集合来自 Consult/Listening/AssessmentOrderStatus 非终态并集）。 */
@Mapper
public interface UnfinishedOrderMapper {

    @Select("<script>SELECT COUNT(*) FROM service_order WHERE user_id = #{userId} AND status IN "
            + "<foreach collection='statuses' item='s' open='(' separator=',' close=')'>#{s}</foreach></script>")
    int countUnfinished(@Param("userId") long userId, @Param("statuses") List<String> statuses);
}