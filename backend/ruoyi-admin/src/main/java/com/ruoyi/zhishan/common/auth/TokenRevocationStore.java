package com.ruoyi.zhishan.common.auth;

/**
 * 访问令牌撤销存储（jti 黑名单 + 用户级全量失效水位）。S1 起由 Redis 实现（多实例共享），测试用内存实现。
 * S3（API-USER-02 注销）：{@link #revokeAllForUser} 记录用户级水位 epochSecond，早于该时刻签发的 token 全部失效（TC-006 会话失效）。
 */
public interface TokenRevocationStore {
    /** 记录被撤销的 jti；ttlSeconds 为令牌剩余有效期，到期自动清理。 */
    void revoke(String jti, long ttlSeconds);

    boolean isRevoked(String jti);

    /** 用户级全量失效：epochSecond 之前（含该秒）签发的令牌全部视为失效；ttlSeconds 为水位保留时长。 */
    default void revokeAllForUser(long userId, long epochSecond, long ttlSeconds) {
    }

    /** 用户级失效水位（epochSecond）；从未全量失效返回 0。 */
    default long userRevokedBefore(long userId) {
        return 0L;
    }
}