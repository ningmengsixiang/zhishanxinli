package com.ruoyi.zhishan.common;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** JSON 列（counselor_cert.payload / counselor_profile_item.payload / counselor.* JSON）轻量读写工具。 */
public final class JsonUtil {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonUtil() {}

    public static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalArgumentException("JSON 序列化失败", e);
        }
    }

    /** 读取 JSON 对象；空串/非法/非对象统一返回空 LinkedHashMap。 */
    public static Map<String, Object> toMap(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try {
            Map<String, Object> map = MAPPER.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {});
            return map == null ? new LinkedHashMap<>() : map;
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    /** 读取 JSON 数组；空串/非法/非数组统一返回空列表。 */
    public static List<Object> toList(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            List<Object> list = MAPPER.readValue(json, new TypeReference<ArrayList<Object>>() {});
            return list == null ? new ArrayList<>() : list;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
}