package com.ruoyi.zhishan.common.auth;

/**
 * 访问令牌撤销存储（jti 黑名单）。S1 起由 Redis 实现（多实例共享），测试用内存实现。
 */
public interface TokenRevocationStore {
    /** 记录被撤销的 jti；ttlSeconds 为令牌剩余有效期，到期自动清理。 */
    void revoke(String jti, long ttlSeconds);

    boolean isRevoked(String jti);
}