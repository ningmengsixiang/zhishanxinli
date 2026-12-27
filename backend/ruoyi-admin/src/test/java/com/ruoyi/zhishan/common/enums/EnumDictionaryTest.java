package com.ruoyi.zhishan.common.enums;

import com.ruoyi.zhishan.common.TestPaths;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** TK-003：SDD §2 枚举字典逐项对照测试（27 个枚举，类与取值必须与 SDD 完全一致）。 */
class EnumDictionaryTest {
    private static final List<Class<? extends Enum<?>>> ENUM_CLASSES = List.of(
            OrderType.class, ServiceMode.class, ConsultOrderStatus.class, ConsultSubStatus.class,
            ListeningOrderStatus.class, AssessmentOrderStatus.class, AppointmentStatus.class,
            ConversationStatus.class, MessageType.class, CallStatus.class, ExtraTimeStatus.class,
            DispatchStatus.class, WalletBalanceType.class, WalletBizType.class, WithdrawStatus.class,
            EndReason.class, WorkStatus.class, AdminRoleType.class, ReviewTargetType.class,
            ReviewStatus.class, TicketStatus.class, AccessStatus.class, RefundStatus.class,
            RefundResponsibility.class, ConfigStatus.class, ContentStatus.class, AdminAuditAction.class);

    private static Map<String, List<String>> parseSddDictionary() throws Exception {
        List<String> lines = Files.readAllLines(TestPaths.docs("05_SDD_系统详细设计文档_V1.0.md"), StandardCharsets.UTF_8);
        Map<String, List<String>> dict = new LinkedHashMap<>();
        boolean inSection = false;
        Pattern row = Pattern.compile("^\\|\\s*`([A-Za-z]+)`\\s*\\|([^|]+)\\|.*$");
        Pattern tick = Pattern.compile("`([A-Z_]+)`");
        for (String line : lines) {
            if (line.startsWith("## 2. ")) { inSection = true; continue; }
            if (inSection && line.startsWith("## ")) break;
            if (!inSection) continue;
            Matcher m = row.matcher(line);
            if (!m.matches()) continue;
            List<String> values = new ArrayList<>();
            Matcher t = tick.matcher(m.group(2));
            while (t.find()) values.add(t.group(1));
            if (!values.isEmpty()) dict.put(m.group(1), values);
        }
        return dict;
    }

    @Test
    void dictionaryHas27EnumsAndAllExistAsJavaEnums() throws Exception {
        Map<String, List<String>> sdd = parseSddDictionary();
        assertEquals(27, sdd.size(), "SDD §2 应解析出 27 个枚举");
        assertEquals(27, ENUM_CLASSES.size());
        for (String name : sdd.keySet()) {
            Class<?> clazz = Class.forName("com.ruoyi.zhishan.common.enums." + name);
            assertTrue(clazz.isEnum(), name + " 应为 Java enum");
        }
    }

    @Test
    void everyEnumValuesMatchSddExactlyInOrder() throws Exception {
        Map<String, List<String>> sdd = parseSddDictionary();
        for (Class<? extends Enum<?>> clazz : ENUM_CLASSES) {
            List<String> docValues = sdd.get(clazz.getSimpleName());
            assertNotNull(docValues, "SDD 缺少枚举 " + clazz.getSimpleName());
            List<String> javaValues = new ArrayList<>();
            for (Enum<?> c : clazz.getEnumConstants()) javaValues.add(c.name());
            assertEquals(docValues, javaValues, clazz.getSimpleName() + " 取值/顺序与 SDD §2 不一致");
        }
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void everyEnumValueRoundTripsThroughValueOf() {
        for (Class clazz : ENUM_CLASSES) {
            Object[] constants = clazz.getEnumConstants();
            assertTrue(constants.length > 0, clazz.getSimpleName() + " 不能为空");
            for (Object c : constants) {
                assertEquals(c, Enum.valueOf(clazz, ((Enum<?>) c).name()));
                assertFalse(((Enum<?>) c).name().isBlank());
            }
        }
    }
}
