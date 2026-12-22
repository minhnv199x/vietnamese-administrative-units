package vn.pmtn.vnadmin.normalization;

/**
 * Public normalization status (plan v1.2.1): only two business values.
 * Partial parse results are expressed via {@code partialNormalized} under {@link #UNRESOLVED}.
 */
public enum NormalizationStatus {
    /** Trusted full result — consumer may replace raw input. */
    NORMALIZED,
    /** Not fully trusted; may still expose {@code partialNormalized}. */
    UNRESOLVED
}
