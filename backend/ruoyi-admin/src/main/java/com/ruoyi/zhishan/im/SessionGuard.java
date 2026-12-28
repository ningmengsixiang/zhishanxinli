package com.ruoyi.zhishan.im;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.im.mapper.ImMapper;

/**
 * 会话守卫（TK-025；SDD §4.3 / §5.3；PRD 7.2 / 7.3 / 7.5；TC-037 / TC-040）：
 * - 参与方校验：仅会话的用户本人或该会话对应的咨询师可读可发；否则 403 AUTH_FORBIDDEN；会话不存在 400 COMMON_PARAM_INVALID。
 * - 只读判定：conversation.read_only=1 或 status=ENDED → 409 SESSION_READ_ONLY「会话已结束，仅可查看」。
 * - 服务时段判定：订单会话仅 SERVING（服务中）可收发；PENDING（服务尚未开始）→ 409 CALL_OUTSIDE_SERVICE「当前不在服务时间内」；
 *   售前私聊 OPEN 可收发、不计时不计费（SDD §4.3）。
 */
public final class SessionGuard {
    public static final String ROLE_USER = "USER";
    public static final String ROLE_COUNSELOR = "COUNSELOR";
    public static final String READ_ONLY_MSG = "会话已结束，仅可查看";
    public static final String OUTSIDE_SERVICE_MSG = "当前不在服务时间内";
    public static final String NOT_STARTED_MSG = "服务尚未开始";

    private final ImMapper mapper;
    private final CounselorMapper counselors;

    public SessionGuard(ImMapper mapper, CounselorMapper counselors) {
        this.mapper = mapper;
        this.counselors = counselors;
    }

    /** 当前账号在会话中的参与身份（USER / COUNSELOR）。 */
    public record Participant(ImConversationRow conv, String role, CounselorRow myCounselor) {}

    public Participant requireParticipant(long userId, long sessionId) {
        ImConversationRow conv = mapper.findConversation(sessionId);
        if (conv == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "会话不存在");
        if (conv.getUserId() != null && conv.getUserId() == userId) {
            return new Participant(conv, ROLE_USER, null);
        }
        CounselorRow my = counselors.findByUserId(userId);
        if (my != null && conv.getCounselorId() != null && conv.getCounselorId().equals(my.getId())) {
            return new Participant(conv, ROLE_COUNSELOR, my);
        }
        throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权执行该操作");
    }

    /** 发送消息 / 发起通话前的统一守卫：只读 → SESSION_READ_ONLY；订单会话未到服务中 → CALL_OUTSIDE_SERVICE。 */
    public void requireSendable(ImConversationRow conv) {
        if (Boolean.TRUE.equals(conv.getReadOnly()) || ImConversationRow.STATUS_ENDED.equals(conv.getStatus())) {
            throw new ApiException(ErrorCode.SESSION_READ_ONLY, READ_ONLY_MSG);
        }
        if (ImConversationRow.TYPE_ORDER.equals(conv.getType())) {
            if (!ImConversationRow.STATUS_SERVING.equals(conv.getStatus())) {
                throw new ApiException(ErrorCode.CALL_OUTSIDE_SERVICE, OUTSIDE_SERVICE_MSG);
            }
        } else if (ImConversationRow.TYPE_PRESALE.equals(conv.getType())) {
            if (!ImConversationRow.STATUS_OPEN.equals(conv.getStatus())) {
                throw new ApiException(ErrorCode.SESSION_READ_ONLY, READ_ONLY_MSG);
            }
        } else {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "会话类型不支持");
        }
    }

    /** 当前不可发送的原因（供详情 / 列表展示输入区置灰提示）；可发送返回 null。 */
    public static String disabledReason(ImConversationRow conv) {
        if (Boolean.TRUE.equals(conv.getReadOnly()) || ImConversationRow.STATUS_ENDED.equals(conv.getStatus())) {
            return READ_ONLY_MSG;
        }
        if (ImConversationRow.TYPE_ORDER.equals(conv.getType()) && !ImConversationRow.STATUS_SERVING.equals(conv.getStatus())) {
            return NOT_STARTED_MSG;
        }
        if (ImConversationRow.TYPE_PRESALE.equals(conv.getType()) && !ImConversationRow.STATUS_OPEN.equals(conv.getStatus())) {
            return READ_ONLY_MSG;
        }
        return null;
    }
}