package com.ruoyi.zhishan.common;

import java.nio.file.Files;
import java.nio.file.Path;

/** 测试辅助：从 Maven 运行目录（backend/ruoyi-admin）向上定位仓库 docs 目录。 */
public final class TestPaths {
    private TestPaths() {}

    public static Path repoRoot() {
        Path p = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < 6 && p != null; i++) {
            if (Files.isDirectory(p.resolve("docs")) && Files.isDirectory(p.resolve("backend"))) return p;
            p = p.getParent();
        }
        throw new IllegalStateException("repo root not found from " + System.getProperty("user.dir"));
    }

    public static Path docs(String relative) { return repoRoot().resolve("docs").resolve(relative); }
}
