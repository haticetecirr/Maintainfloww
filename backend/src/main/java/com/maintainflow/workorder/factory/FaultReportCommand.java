package com.maintainflow.workorder.factory;

import com.maintainflow.workorder.ProductionImpact;

/**
 * The data an operator enters when reporting a fault (FR-7). The reporter and the report
 * time are not part of it: the system records them automatically.
 */
public record FaultReportCommand(String title, String description, ProductionImpact impact, boolean safetyRisk) {
}
