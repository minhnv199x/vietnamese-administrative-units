package vn.pmtn.vnadmin.normalization.admin;

/** How an administrative mention typed by the user relates to the selected ward. */
public enum MentionStatus {
    MATCHES_SELECTED,
    /** A pre-2025 unit inside the selected province's former territory. */
    LEGACY,
    /** A current unit other than the selection, or a legacy unit outside the selected province. */
    CONFLICT,
    /** Explicit administrative prefix but the name is not in any catalog. */
    UNKNOWN
}
