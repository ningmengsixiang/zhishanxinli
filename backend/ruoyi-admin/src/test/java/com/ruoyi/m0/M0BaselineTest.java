package com.ruoyi.m0;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** M0 test scaffold: asserts the frozen baseline is present for the build. */
class M0BaselineTest {
    @Test
    void frozenBaselinePresent() throws IOException {
        Path root = Path.of("..", "..");
        Path matrix = root.resolve("docs/03-quality/MATRIX.csv");
        Path readiness = root.resolve("docs/00-governance/READINESS-001.md");
        assertTrue(Files.exists(matrix), "MATRIX.csv must exist: " + matrix.toAbsolutePath());
        assertTrue(Files.exists(readiness), "READINESS-001.md must exist");
        String text = Files.readString(matrix);
        assertTrue(text.contains("REQ-002,US-001,SC-001"), "first matrix row exists");
        assertTrue(text.contains("1.1.0"), "baseline version 1.1.0");
    }
}
