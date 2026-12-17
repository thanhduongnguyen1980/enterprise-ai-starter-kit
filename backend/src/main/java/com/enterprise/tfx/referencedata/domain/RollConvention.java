package com.enterprise.tfx.referencedata.domain;

/**
 * Standard FX/Money-Market date roll conventions for adjusting non-business dates.
 */
public enum RollConvention {
    /** Roll forward to the next good business day. */
    FOLLOWING,
    /** Roll forward to the next good business day unless that crosses into the next calendar month, in which case roll backward. */
    MODIFIED_FOLLOWING,
    /** Roll backward to the previous good business day. */
    PRECEDING,
    /** Roll backward to the previous good business day unless that crosses into the previous calendar month, in which case roll forward. */
    MODIFIED_PRECEDING
}
