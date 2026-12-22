package vn.pmtn.vnadmin.normalization;

/** Semantic role of text diverted from the primary address stream (plan v1.1 §4.1). */
public enum SideContentKind {
    ALTERNATE_ADDRESS,
    FORMER_ADDRESS,
    ACCESS_INFORMATION,
    ALIAS,
    LANDMARK_RELATION,
    OPERATIONAL_NOTE,
    UNKNOWN_NOTE
}
