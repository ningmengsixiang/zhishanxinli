package com.ruoyi.zhishan.s3;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.auth.AuthContext;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** TK-009 / TC-098：我的相册（新增、批量上传、排序、修改封面、改标题、删除与封面回退、越权 403）。 */
class CounselorAlbumServiceTest {
    private S3TestStack stack;
    private long userId;
    private AuthContext ctx;

    @BeforeEach void setUp() {
        stack = new S3TestStack();
        userId = stack.newUser("13800001234");
        ctx = new AuthContext(userId, "USER", "t");
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> items(Map<String, Object> resp) {
        return (List<Map<String, Object>>) resp.get("items");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cover(Map<String, Object> resp) {
        return (Map<String, Object>) resp.get("cover");
    }

    private Map<String, Object> add(String url, String title) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("imageUrl", url);
        if (title != null) req.put("title", title);
        return stack.albums.post(ctx, req);
    }

    @Test void tc098_addSortSetCoverUpdateTitleDeleteAndCoverFallback() {
        Map<String, Object> first = add("https://cdn.example.com/1.jpg", "咨询室");
        assertEquals(1, first.get("total"));
        long id1 = ((Number) items(first).get(0).get("id")).longValue();
        assertEquals(id1, ((Number) cover(first).get("id")).longValue(), "首张自动设为封面");
        assertEquals(1, items(first).get(0).get("sortOrder"));

        Map<String, Object> batch = new LinkedHashMap<>();
        batch.put("items", List.of(
                Map.of("imageUrl", "https://cdn.example.com/2.jpg"),
                Map.of("imageUrl", "https://cdn.example.com/3.jpg", "title", "团辅室")));
        Map<String, Object> afterBatch = stack.albums.post(ctx, batch);
        assertEquals(3, afterBatch.get("total"));
        assertEquals(id1, ((Number) cover(afterBatch).get("id")).longValue(), "已有封面不被覆盖");
        long id2 = ((Number) items(afterBatch).get(1).get("id")).longValue();
        long id3 = ((Number) items(afterBatch).get(2).get("id")).longValue();
        assertEquals(List.of(2, 3), List.of(items(afterBatch).get(1).get("sortOrder"), items(afterBatch).get(2).get("sortOrder")));

        Map<String, Object> sortReq = new LinkedHashMap<>();
        sortReq.put("action", "sort");
        sortReq.put("ids", List.of(id3, id2, id1));
        Map<String, Object> sorted = stack.albums.post(ctx, sortReq);
        assertEquals(List.of(id3, id2, id1), items(sorted).stream().map(i -> ((Number) i.get("id")).longValue()).toList());
        assertEquals(List.of(1, 2, 3), items(sorted).stream().map(i -> i.get("sortOrder")).toList());

        Map<String, Object> coverReq = new LinkedHashMap<>();
        coverReq.put("action", "setCover");
        coverReq.put("id", id2);
        Map<String, Object> covered = stack.albums.post(ctx, coverReq);
        assertEquals(id2, ((Number) cover(covered).get("id")).longValue());
        assertEquals(1, items(covered).stream().filter(i -> Boolean.TRUE.equals(i.get("isCover"))).count());

        Map<String, Object> titleReq = new LinkedHashMap<>();
        titleReq.put("action", "updateTitle");
        titleReq.put("id", id2);
        titleReq.put("title", "沙盘室");
        Map<String, Object> retitled = stack.albums.post(ctx, titleReq);
        assertEquals("沙盘室", items(retitled).stream().filter(i -> ((Number) i.get("id")).longValue() == id2)
                .findFirst().orElseThrow().get("title"));

        Map<String, Object> afterDeleteCover = stack.albums.delete(ctx, List.of(id2));
        assertEquals(2, afterDeleteCover.get("total"));
        assertEquals(id3, ((Number) cover(afterDeleteCover).get("id")).longValue(), "封面被删后自动回退到剩余第一张");

        Map<String, Object> afterDeleteAll = stack.albums.delete(ctx, List.of(id1, id3));
        assertEquals(0, afterDeleteAll.get("total"));
        assertNull(afterDeleteAll.get("cover"));
    }

    @Test void addValidatesImageUrlItemsAndActions() {
        assertEquals("图片地址不能为空", S3TestStack.expectApiError(
                () -> stack.albums.post(ctx, Map.of("title", "无图"))).getMessage());
        assertEquals("图片地址长度不能超过 255 个字符", S3TestStack.expectApiError(
                () -> add("https://" + "a".repeat(260), null)).getMessage());
        assertEquals("不支持的相册操作：archive", S3TestStack.expectApiError(
                () -> stack.albums.post(ctx, Map.of("action", "archive"))).getMessage());
        assertEquals("请提供排序 ids", S3TestStack.expectApiError(
                () -> stack.albums.post(ctx, Map.of("action", "sort", "ids", List.of()))).getMessage());
        assertEquals("相册图片不存在", S3TestStack.expectApiError(
                () -> stack.albums.post(ctx, Map.of("action", "setCover", "id", 9999))).getMessage());
        assertEquals("请选择要删除的相册图片", S3TestStack.expectApiError(
                () -> stack.albums.delete(ctx, new ArrayList<>())).getMessage());
    }

    @Test void sortRejectsListsThatDoNotMatchAlbums() {
        Map<String, Object> two = add("https://cdn.example.com/1.jpg", null);
        long id1 = ((Number) items(two).get(0).get("id")).longValue();
        Map<String, Object> req = Map.of("action", "sort", "ids", List.of(id1, 8888L));
        assertEquals("排序列表与相册不一致", S3TestStack.expectApiError(
                () -> stack.albums.post(ctx, req)).getMessage());
    }

    @Test void operationsOnOthersAlbumAreForbidden() {
        Map<String, Object> mine = add("https://cdn.example.com/1.jpg", "我的");
        long albumId = ((Number) items(mine).get(0).get("id")).longValue();
        long otherUser = stack.newUser("13900001111");
        AuthContext otherCtx = new AuthContext(otherUser, "USER", "t2");

        ApiException coverErr = S3TestStack.expectApiError(
                () -> stack.albums.post(otherCtx, Map.of("action", "setCover", "id", albumId)));
        assertEquals("AUTH_FORBIDDEN", coverErr.errorCode());
        assertEquals(403, coverErr.httpStatus());

        ApiException deleteErr = S3TestStack.expectApiError(() -> stack.albums.delete(otherCtx, List.of(albumId)));
        assertEquals("AUTH_FORBIDDEN", deleteErr.errorCode());
        assertNotNull(stack.albumMapper.findById(albumId), "越权删除不得生效");
        assertEquals(1, items(stack.albums.list(userId)).size());
    }
}