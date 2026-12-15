package com.apexac.check;

/** Metadata and enable state for a detection check. Phase 1 registers no concrete checks. */
public interface Check {
    String id();
    String name();
    CheckCategory category();
    boolean isEnabled();
    void setEnabled(boolean enabled);
}
