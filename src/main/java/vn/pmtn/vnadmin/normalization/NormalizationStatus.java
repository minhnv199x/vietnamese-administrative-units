package vn.pmtn.vnadmin.normalization;

public enum NormalizationStatus {
    /** Every part of the detail address was recognized (warnings may still apply). */
    NORMALIZED,
    /** Some parts recognized, some kept verbatim in {@code unresolvedComponents}. */
    PARTIALLY_NORMALIZED,
    /** No detail component recognized; ward and province still come from {@code wardCode}. */
    UNRESOLVED
}
