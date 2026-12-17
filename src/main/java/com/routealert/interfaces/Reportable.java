package com.routealert.interfaces;

import java.time.LocalDateTime;

/**
 * Contract for domain entities that describe a reportable road event or disruption.
 */
public interface Reportable {

    String getReportSummary();

    String getAffectedLocation();

    boolean isActiveAt(LocalDateTime moment);
}
