package com.ruoyi.zhishan.supplement;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*; import java.util.*; import java.util.regex.*;
import org.junit.jupiter.api.Test;
class DesignTokenConsistencyTest {
  @Test void tc083_fourPlatformTokensCoverDesignTokens() throws Exception {
    Path p=Path.of("..","..","智善心理在线_设计系统与UI_Kit规范","tokens_and_code");
    String main=Files.readString(p.resolve("design-tokens.json"));
    Set<String> vals=new HashSet<>(); Matcher m=Pattern.compile("#[0-9A-Fa-f]{6}").matcher(main); while(m.find()) vals.add(m.group().toUpperCase());
    for(String f:List.of("Android/ZhishanTheme.kt","SwiftUI/ZhishanUIKit.swift","HarmonyOS/ZhishanTokens.ets","MiniProgram/zhishan-tokens.wxss")) {
      String t=Files.readString(p.resolve(f)); Matcher mm=Pattern.compile("#([0-9A-Fa-f]{6})|0x(?:FF)?([0-9A-Fa-f]{6})").matcher(t); Set<String> got=new HashSet<>();
      while(mm.find()) got.add("#"+(mm.group(1)!=null?mm.group(1):mm.group(2)).toUpperCase());
      Set<String> miss=new HashSet<>(vals); miss.removeAll(got); assertTrue(miss.isEmpty(),f+" missing "+miss);
    }
  }
}
