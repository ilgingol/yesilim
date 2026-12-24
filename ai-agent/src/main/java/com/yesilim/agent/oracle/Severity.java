package com.yesilim.agent.oracle;

/** Bulgunun ağırlığı. */
public enum Severity {
    /** Güvenlik ya da kararlılık ihlali; pipeline durur. */
    CRITICAL,
    /** İnsanın bakması gereken sapma; pipeline'ı durdurmaz. */
    WARNING
}
