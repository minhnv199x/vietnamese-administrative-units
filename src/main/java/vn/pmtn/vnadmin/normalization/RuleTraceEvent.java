package vn.pmtn.vnadmin.normalization;

/**
 * Minimal decision audit entry (Phase 1). Not yet exposed on the public API response.
 *
 * @param ruleId   stable identifier, e.g. {@code SAN.PAREN_STRIP}, {@code REC.PATTERN}
 * @param stage    pipeline stage: {@code sanitize}, {@code recognize}, {@code validate}, {@code format}
 * @param action   short verb: {@code strip}, {@code accept}, {@code flag}, {@code unresolved}
 * @param rawStart inclusive offset in raw detail, or {@code null} when unknown
 * @param rawEnd   exclusive offset in raw detail, or {@code null} when unknown
 * @param detail   human-readable evidence (matched text, type, warning code, …)
 */
public record RuleTraceEvent(
        String ruleId,
        String stage,
        String action,
        Integer rawStart,
        Integer rawEnd,
        String detail) {

    public static RuleTraceEvent of(String ruleId, String stage, String action, String detail) {
        return new RuleTraceEvent(ruleId, stage, action, null, null, detail);
    }

    public static RuleTraceEvent span(String ruleId, String stage, String action, int rawStart, int rawEnd,
                                      String detail) {
        return new RuleTraceEvent(ruleId, stage, action, rawStart, rawEnd, detail);
    }
}
