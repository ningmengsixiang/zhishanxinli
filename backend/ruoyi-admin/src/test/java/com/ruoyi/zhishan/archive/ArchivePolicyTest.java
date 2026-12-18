package com.ruoyi.zhishan.archive;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class ArchivePolicyTest {
  @Test void tc231_archiveAndCleanupBoundaries() {
    assertFalse(ArchivePolicy.mayDeleteOutbox(false,30)); assertFalse(ArchivePolicy.mayDeleteOutbox(true,6)); assertTrue(ArchivePolicy.mayDeleteOutbox(true,7));
    assertFalse(ArchivePolicy.mayArchiveAudit(364)); assertTrue(ArchivePolicy.mayArchiveAudit(365));
    assertFalse(ArchivePolicy.mayArchiveMessages(5)); assertTrue(ArchivePolicy.mayArchiveMessages(6));
    assertTrue(ArchivePolicy.objectStorageLifecycleConfigurable());
  }
}
