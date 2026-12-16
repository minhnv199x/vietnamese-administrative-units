package vn.pmtn.vnadmin.normalization.rules;

/**
 * One meaning of an abbreviation.
 *
 * @param keepPrefix keep the abbreviation inside the value, e.g. {@code BT4-12} stays {@code Biệt thự BT4-12}
 */
public record AbbreviationSense(SenseCondition when, ComponentType type, String label, boolean keepPrefix) {
}
