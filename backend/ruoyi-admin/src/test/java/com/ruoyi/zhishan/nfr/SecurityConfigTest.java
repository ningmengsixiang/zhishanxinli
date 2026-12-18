package com.ruoyi.zhishan.nfr;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*; import org.junit.jupiter.api.Test;
class SecurityConfigTest {
 @Test void tc204_noHardcodedSecretsAndTlsConfigReview() throws Exception {
  String app=Files.readString(Path.of("src/main/resources/application.yml")); String druid=Files.readString(Path.of("src/main/resources/application-druid.yml"));
  String prod=Files.readString(Path.of("..","..",".env.production.example")); String env=Files.readString(Path.of("..","..",".env.example"));
  for(String bad:new String[]{"abcdefghijklmnopqrstuvwxyz","RuoYi@2026","ruoyi123","login-password: 123456"}){ assertFalse(app.contains(bad)); assertFalse(druid.contains(bad)); }
  assertTrue(app.contains("${TOKEN_SECRET:}")); assertTrue(app.contains("${REDIS_PASSWORD:}")); assertTrue(druid.contains("${DB_PASSWORD:}")); assertTrue(druid.contains("useSSL=true"));
  assertTrue(prod.contains("useSSL=true&requireSSL=true")&&prod.contains("rediss://")&&prod.contains("AT_REST_ENCRYPTION=true"));
  assertTrue(env.contains("JWT_SECRET=replace-with-32-plus-random-bytes")); assertFalse(env.contains("abcdefghijklmnopqrstuvwxyz"));
 }
}
