package vn.pmtn.vnadmin.normalization;

/**
 * Ledger entry for text intentionally removed from the detail stream (Phase 2).
 *
 * @param text     removed content (without surrounding parentheses when applicable)
 * @param reason   warning / reason code name, e.g. {@code PARENTHETICAL_NOTE_REMOVED}
 * @param ruleId   stable rule id, e.g. {@link RuleIds#SAN_PAREN_STRIP}
 * @param rawStart inclusive raw offset, or {@code -1} if unknown
 * @param rawEnd   exclusive raw offset, or {@code -1} if unknown
 */
public record RemovedContent(String text, String reason, String ruleId, int rawStart, int rawEnd) {}
