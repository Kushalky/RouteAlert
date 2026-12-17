package com.routealert.interfaces;

import com.routealert.enums.ReportStatus;

/**
 * Contract for entities that undergo administrative verification and lifecycle transitions.
 */
public interface Verifiable {

    ReportStatus getVerificationStatus();

    boolean isVerified();

    void verify(String remarks);

    void reject(String remarks);
}
