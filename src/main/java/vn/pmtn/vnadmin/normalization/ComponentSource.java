package vn.pmtn.vnadmin.normalization;

/** Evidence behind a component, so clients can tell verified data from positional inference (VADS B.17). */
public enum ComponentSource {
    KEYWORD,
    ABBREVIATION,
    /** Recognized by shape, e.g. a leading house number. */
    PATTERN,
    /** Inferred from position only; always accompanied by an {@code *_UNVERIFIED} warning. */
    CONTEXT_INFERENCE,
    ADMIN_REFERENCE
}
