package vn.pmtn.vnadmin.normalization;

/**
 * Non-primary address information preserved with a semantic kind.
 * Must not be flattened into {@code normalizedDetail} as primary components.
 */
public record SideContent(SideContentKind kind, String text, int rawStart, int rawEnd) {}
