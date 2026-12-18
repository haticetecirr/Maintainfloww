package com.maintainflow.equipment;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/**
 * Unit tests of the repeated-failure rule (FR-31).
 */
class RepeatedFailureDetectorTest {

    private final RepeatedFailureDetector detector = new RepeatedFailureDetector();

    @Test
    void normalEquipmentNeedsThreeFaults() {  // TC-FR-31-1
        assertThat(detector.isRepeatedFailure(Criticality.NORMAL, 2)).isFalse();
        assertThat(detector.isRepeatedFailure(Criticality.NORMAL, 3)).isTrue();
        assertThat(detector.isRepeatedFailure(Criticality.NORMAL, 7)).isTrue();
    }

    @Test
    void criticalEquipmentNeedsTwoFaults() {  // TC-FR-31-2
        assertThat(detector.isRepeatedFailure(Criticality.CRITICAL, 1)).isFalse();
        assertThat(detector.isRepeatedFailure(Criticality.CRITICAL, 2)).isTrue();
    }

    @Test
    void noFaultsIsNeverRepeatedFailure() {  // TC-FR-31-3
        assertThat(detector.isRepeatedFailure(Criticality.CRITICAL, 0)).isFalse();
        assertThat(detector.isRepeatedFailure(Criticality.NORMAL, 0)).isFalse();
    }

    @Test
    void windowIsNinetyDays() {  // TC-FR-31-4
        LocalDateTime now = LocalDateTime.of(2026, 12, 17, 10, 0);
        assertThat(detector.windowStart(now)).isEqualTo(LocalDateTime.of(2026, 9, 18, 10, 0));
    }
}
