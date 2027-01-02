package com.ruoyi.zhishan.s3;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.auth.AuthContext;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** TK-009 / TC-045..047 / TC-097：专业信息（10 模块）、执业档案、受训/体验/督导统计、审核与归属校验。 */
class CounselorProfileServiceTest {
    private S3TestStack stack;
    private long userId;
    private AuthContext ctx;

    @BeforeEach void setUp() {
        stack = new S3TestStack();
        userId = stack.newUser("13800001234");
        ctx = new AuthContext(userId, "USER", "t");
    }

    private static Map<String, Object> req(String category, Long id, Map<String, Object> payload) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("category", category);
        if (id != null) req.put("id", id);
        req.put("payload", payload);
        return req;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> itemOf(Map<String, Object> saved) {
        return (Map<String, Object>) saved.get("item");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> section(Map<String, Object> resp, String category) {
        return (Map<String, Object>) ((Map<String, Object>) resp.get("sections")).get(category);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> stats(Map<String, Object> resp) {
        return (Map<String, Object>) resp.get("stats");
    }

    private static Map<String, Object> qualification(String name) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("name", name);
        p.put("certNo", "ZS-001");
        p.put("issuedAt", "2020-06-01");
        p.put("issuer", "中国心理学会");
        p.put("images", List.of("https://cdn.example.com/q1.jpg"));
        return p;
    }

    private static Map<String, Object> training(double hours, String termType) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("organizer", "某心理研究院");
        p.put("name", "认知行为疗法长程培训");
        p.put("form", "OFFLINE");
        p.put("startAt", "2023-01-01");
        p.put("endAt", "2023-12-31");
        p.put("hours", hours);
        p.put("teacher", "李老师");
        p.put("termType", termType);
        p.put("images", List.of("https://cdn.example.com/t1.jpg"));
        return p;
    }

    @Test void initialProfileHasZeroCompletenessAndEmptyStats() {
        Map<String, Object> view = stack.profiles.get(userId, null);
        assertEquals(0, view.get("completeness"));
        assertEquals(13, ((Map<?, ?>) view.get("sections")).size(), "10 专业模块 + 3 个执业档案分类");
        assertEquals(0L, stats(view).get("trainingHours"));
        assertEquals(0L, stats(view).get("serviceHours"));
        List<?> cards = (List<?>) view.get("dataCards");
        assertEquals(4, cards.size(), "数据卡：服务时长 / 专业受训 / 督导时长 / 个人体验");
        Map<?, ?> my = (Map<?, ?>) view.get("my");
        assertEquals(0, my.get("fansCount"));
        assertEquals(5, ((List<?>) my.get("entries")).size());
        assertEquals(List.of(), ((Map<?, ?>) view.get("homepage")).get("titleTags"));
    }

    @Test void specialtySavedDirectlyAndFiltersSection() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("specialties", List.of("焦虑", "抑郁", "婚恋"));
        payload.put("styles", List.of("温暖", "沉稳"));
        Map<String, Object> saved = stack.profiles.save(ctx, req("SPECIALTY", null, payload));
        assertEquals("APPROVED", itemOf(saved).get("status"), "擅长领域无需审核");
        assertEquals(10, saved.get("completeness"));
        assertEquals(List.of("焦虑", "抑郁", "婚恋"), stack.counselorMapper.findByUserId(userId).toAccount().specialties());

        Map<String, Object> filtered = stack.profiles.get(userId, "SPECIALTY");
        assertEquals(1, ((Map<?, ?>) filtered.get("sections")).size());
        assertEquals("SPECIALTY", section(filtered, "SPECIALTY").get("category"));

        Map<String, Object> tooMany = new LinkedHashMap<>();
        tooMany.put("specialties", List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13"));
        assertEquals("擅长领域标签最多 12 个", S3TestStack.expectApiError(
                () -> stack.profiles.save(ctx, req("SPECIALTY", null, tooMany))).getMessage());
        assertEquals("category 不合法", S3TestStack.expectApiError(
                () -> stack.profiles.save(ctx, req("UNKNOWN", null, payload))).getMessage());
    }

    @Test void qualificationItemGoesPendingLockedThenApproveAndReedit() {
        Map<String, Object> saved = stack.profiles.save(ctx, req("QUALIFICATION", null, qualification("心理咨询师证")));
        long itemId = ((Number) itemOf(saved).get("id")).longValue();
        assertEquals("PENDING", itemOf(saved).get("status"));
        assertEquals(10, saved.get("completeness"));
        assertEquals(1, stack.reviewMapper.tasks.size());
        assertEquals("PROFILE_ITEM", stack.reviewMapper.tasks.get(0).getBizType());

        ApiException locked = S3TestStack.expectApiError(
                () -> stack.profiles.save(ctx, req("QUALIFICATION", itemId, qualification("改名称"))));
        assertEquals("该条目审核中，暂不可修改", locked.getMessage());

        Map<String, Object> approved = stack.profiles.approve(itemId, 9001);
        assertEquals("APPROVED", approved.get("status"));
        assertEquals(1, stack.reviewMapper.logs.size());

        Map<String, Object> reEdited = stack.profiles.save(ctx, req("QUALIFICATION", itemId, qualification("心理咨询师证（更新）")));
        assertEquals("PENDING", itemOf(reEdited).get("status"), "已通过条目修改后重新进入审核");
        assertEquals(itemId, ((Number) itemOf(reEdited).get("id")).longValue());
        assertEquals(2, stack.reviewMapper.tasks.size());

        Map<String, Object> rejected = stack.profiles.reject(itemId, 9002, "IMG_UNCLEAR", "证书照片不清晰");
        assertEquals("REJECTED", rejected.get("status"));
        assertEquals("IMG_UNCLEAR", rejected.get("rejectReasonCode"));
        ApiException noReason = S3TestStack.expectApiError(() -> stack.profiles.reject(itemId, 9002, "", ""));
        assertEquals("REVIEW_REASON_REQUIRED", noReason.errorCode());
        // 驳回后可修改重提（同一 item → PENDING）
        Map<String, Object> resubmitted = stack.profiles.save(ctx, req("QUALIFICATION", itemId, qualification("重新提交")));
        assertEquals("PENDING", itemOf(resubmitted).get("status"));
        // 第三次审核：通过后重复审核冲突且不写日志
        stack.profiles.approve(itemId, 9001);
        int logs = stack.reviewMapper.logs.size();
        ApiException conflict = S3TestStack.expectApiError(() -> stack.profiles.approve(itemId, 9003));
        assertEquals("REVIEW_STATE_CONFLICT", conflict.errorCode());
        assertEquals(logs, stack.reviewMapper.logs.size());
    }

    @Test void trainingSupervisionPersonalExperienceStatsUseApprovedItemsOnly() {
        long trainingLong = ((Number) itemOf(stack.profiles.save(ctx, req("TRAINING", null, training(40, "LONG_TERM")))).get("id")).longValue();
        assertEquals(0L, stats(stack.profiles.get(userId, null)).get("trainingHours"), "未审核通过不计入统计");
        stack.profiles.approve(trainingLong, 9001);
        long trainingShort = ((Number) itemOf(stack.profiles.save(ctx, req("TRAINING", null, training(8, "SHORT_TERM")))).get("id")).longValue();
        stack.profiles.approve(trainingShort, 9001);

        Map<String, Object> pe = new LinkedHashMap<>();
        pe.put("content", "个人体验");
        pe.put("startAt", "2022-01-01");
        pe.put("endAt", "2022-12-31");
        pe.put("hours", 12);
        pe.put("leader", "王老师");
        pe.put("leaderQualification", "精神分析督导师");
        pe.put("leaderOrientation", "精神动力学");
        pe.put("images", List.of("https://cdn.example.com/p1.jpg"));
        long peId = ((Number) itemOf(stack.profiles.save(ctx, req("PERSONAL_EXPERIENCE", null, pe))).get("id")).longValue();
        stack.profiles.approve(peId, 9001);

        Map<String, Object> sv = new LinkedHashMap<>();
        sv.put("supervisionType", "INDIVIDUAL");
        sv.put("startAt", "2024-01-01");
        sv.put("endAt", "2024-06-30");
        sv.put("hours", 6);
        sv.put("supervisor", "赵老师");
        sv.put("supervisorQualification", "注册督导师");
        sv.put("supervisorNo", "D-001");
        sv.put("images", List.of("https://cdn.example.com/s1.jpg"));
        long svId = ((Number) itemOf(stack.profiles.save(ctx, req("SUPERVISION", null, sv))).get("id")).longValue();
        stack.profiles.approve(svId, 9001);

        Map<String, Object> ce = new LinkedHashMap<>();
        ce.put("consultType", "INDIVIDUAL");
        ce.put("startAt", "2020-01-01");
        ce.put("endAt", "2024-12-31");
        ce.put("hours", 100);
        ce.put("address", "济宁市任城区");
        ce.put("witness", "刘老师");
        ce.put("witnessPhone", "13800001234");
        ce.put("images", List.of("https://cdn.example.com/c1.jpg"));
        long ceId = ((Number) itemOf(stack.profiles.save(ctx, req("CONSULTING_EXPERIENCE", null, ce))).get("id")).longValue();
        stack.profiles.approve(ceId, 9001);

        Map<String, Object> view = stack.profiles.get(userId, null);
        Map<String, Object> st = stats(view);
        assertEquals(48L, st.get("trainingHours"));
        assertEquals(40L, st.get("trainingLongTermHours"));
        assertEquals(8L, st.get("trainingShortTermHours"));
        assertEquals(12L, st.get("personalExperienceHours"));
        assertEquals(6L, st.get("supervisionHours"));
        assertEquals(6L, st.get("supervisionIndividualHours"));
        assertEquals(100L, st.get("certifiedServiceHours"));
        assertEquals(0L, st.get("serviceHours"), "平台服务时长依赖订单/计时模块，S3 返回 0");
        assertEquals(40, view.get("completeness"), "TRAINING / PERSONAL_EXPERIENCE / SUPERVISION / CONSULTING_EXPERIENCE 4 个模块");

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cards = (List<Map<String, Object>>) view.get("dataCards");
        assertEquals(48L, ((Number) cards.stream().filter(c -> "TRAINING_HOURS".equals(c.get("key"))).findFirst().orElseThrow().get("value")).longValue());
        assertEquals(0L, ((Number) cards.stream().filter(c -> "SERVICE_HOURS".equals(c.get("key"))).findFirst().orElseThrow().get("value")).longValue());
    }

    @Test void trainingValidationRejectsBadHoursFormAndImages() {
        Map<String, Object> p = training(0, "LONG_TERM");
        assertEquals("时长（hours）需大于 0 且不超过 100000", S3TestStack.expectApiError(
                () -> stack.profiles.save(ctx, req("TRAINING", null, p))).getMessage());
        Map<String, Object> badForm = training(10, "LONG_TERM");
        badForm.put("form", "HYBRID");
        assertEquals("培训形式取值不合法", S3TestStack.expectApiError(
                () -> stack.profiles.save(ctx, req("TRAINING", null, badForm))).getMessage());
        Map<String, Object> noImages = training(10, "LONG_TERM");
        noImages.remove("images");
        assertEquals("证明材料至少上传 1 张", S3TestStack.expectApiError(
                () -> stack.profiles.save(ctx, req("TRAINING", null, noImages))).getMessage());
        Map<String, Object> badTerm = training(10, "MID_TERM");
        assertEquals("长程/短程取值不合法", S3TestStack.expectApiError(
                () -> stack.profiles.save(ctx, req("TRAINING", null, badTerm))).getMessage());
    }

    @Test void practiceArchiveIntroBasicAndTitles() {
        Map<String, Object> longIntro = new LinkedHashMap<>();
        longIntro.put("intro", "字".repeat(501));
        assertEquals("个人介绍长度不能超过 500 个字符", S3TestStack.expectApiError(
                () -> stack.profiles.save(ctx, req("PRACTICE_INTRO", null, longIntro))).getMessage());

        Map<String, Object> intro = new LinkedHashMap<>();
        intro.put("avatar", "https://cdn.example.com/avatar.png");
        intro.put("intro", "十年一线心理咨询经验");
        intro.put("message", "陪你看见自己");
        intro.put("venueType", "INSTITUTION");
        intro.put("venueRegion", "山东济宁");
        intro.put("venueAddress", "任城区洮河路任城心理医院");
        Map<String, Object> introSaved = stack.profiles.save(ctx, req("PRACTICE_INTRO", null, intro));
        assertEquals("APPROVED", itemOf(introSaved).get("status"));
        assertEquals("十年一线心理咨询经验", stack.counselorMapper.findByUserId(userId).getBio());
        assertEquals("https://cdn.example.com/avatar.png", stack.counselorMapper.findByUserId(userId).getAvatar());

        Map<String, Object> basicBad = new LinkedHashMap<>();
        basicBad.put("realName", "张三");
        basicBad.put("gender", "MALE");
        basicBad.put("email", "not-an-email");
        assertEquals("邮箱格式不正确", S3TestStack.expectApiError(
                () -> stack.profiles.save(ctx, req("PRACTICE_BASIC", null, basicBad))).getMessage());
        Map<String, Object> basic = new LinkedHashMap<>();
        basic.put("realName", "张三");
        basic.put("gender", "MALE");
        basic.put("birthday", "1990-01-01");
        basic.put("email", "zhangsan@example.com");
        Map<String, Object> basicSaved = stack.profiles.save(ctx, req("PRACTICE_BASIC", null, basic));
        assertEquals("PENDING", itemOf(basicSaved).get("status"));
        long basicId = ((Number) itemOf(basicSaved).get("id")).longValue();
        stack.profiles.approve(basicId, 9001);
        assertEquals("张三", stack.counselorMapper.findByUserId(userId).getName());

        Map<String, Object> fourTitles = new LinkedHashMap<>();
        fourTitles.put("titles", List.of("a", "b", "c", "d"));
        assertEquals("个人头衔最多添加 3 个", S3TestStack.expectApiError(
                () -> stack.profiles.save(ctx, req("PRACTICE_TITLES", null, fourTitles))).getMessage());
        Map<String, Object> titles = new LinkedHashMap<>();
        titles.put("titles", List.of("国家二级心理咨询师", "婚姻家庭咨询师"));
        Map<String, Object> titlesSaved = stack.profiles.save(ctx, req("PRACTICE_TITLES", null, titles));
        long titleId = ((Number) itemOf(titlesSaved).get("id")).longValue();
        assertTrue(stack.counselorMapper.findByUserId(userId).toAccount().titleTags().isEmpty(), "审核通过前不展示头衔");
        stack.profiles.approve(titleId, 9001);
        Map<String, Object> view = stack.profiles.get(userId, null);
        assertEquals(List.of("国家二级心理咨询师", "婚姻家庭咨询师"),
                ((Map<?, ?>) view.get("homepage")).get("titleTags"));
        assertEquals("陪你看见自己", ((Map<?, ?>) view.get("homepage")).get("message"));
    }

    @Test void editingOthersItemIsForbidden() {
        long itemId = ((Number) itemOf(stack.profiles.save(ctx, req("QUALIFICATION", null, qualification("我的证书")))).get("id")).longValue();
        long otherUser = stack.newUser("13900001111");
        AuthContext otherCtx = new AuthContext(otherUser, "USER", "t2");
        ApiException forbidden = S3TestStack.expectApiError(
                () -> stack.profiles.save(otherCtx, req("QUALIFICATION", itemId, qualification("篡改"))));
        assertEquals("AUTH_FORBIDDEN", forbidden.errorCode());
        assertEquals(403, forbidden.httpStatus());
        // 越权失败不得改动原条目
        assertEquals("PENDING", stack.profileMapper.byId.get(itemId).getAuditStatus());
        assertTrue(stack.profileMapper.byId.get(itemId).getPayload().contains("我的证书"));
    }
}