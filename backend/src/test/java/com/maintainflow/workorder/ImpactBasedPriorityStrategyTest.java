package com.maintainflow.workorder;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.workorder.priority.ImpactBasedPriorityStrategy;

/**
 * FR-12 and FR-13 as table-driven tests of the Strategy class (SDD Section 5.3).
 */
class ImpactBasedPriorityStrategyTest {

    private final ImpactBasedPriorityStrategy strategy = new ImpactBasedPriorityStrategy();

    @ParameterizedTest(name = "{0}, safety risk {1}, {2} -> {3}")
    @CsvSource({
            "STOPPED,   false, NORMAL,   URGENT",   // TC-FR-12-1 production stopped
            "STOPPED,   false, CRITICAL, URGENT",
            "NO_IMPACT, true,  NORMAL,   URGENT",   // TC-FR-12-2 safety risk always urgent
            "SLOWED,    true,  NORMAL,   URGENT",
            "SLOWED,    false, CRITICAL, HIGH",     // TC-FR-12-3 slowed on critical equipment
            "SLOWED,    false, NORMAL,   MEDIUM",   // TC-FR-12-4 slowed on normal equipment
            "NO_IMPACT, false, CRITICAL, LOW",      // TC-FR-12-5 no impact
            "NO_IMPACT, false, NORMAL,   LOW"
    })
    void suggestsPriority(ProductionImpact impact, boolean safetyRisk, Criticality criticality, Priority expected) {
        assertThat(strategy.suggest(impact, safetyRisk, criticality)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} -> +{1} days")
    @CsvSource({"URGENT, 1", "HIGH, 3", "MEDIUM, 7", "LOW, 14"})
    void targetDateIsCountedFromCreation(Priority priority, int days) {  // TC-FR-13-1
        LocalDateTime created = LocalDateTime.of(2026, 12, 18, 9, 30);
        assertThat(strategy.targetDate(priority, created)).isEqualTo(created.plusDays(days));
    }
}
