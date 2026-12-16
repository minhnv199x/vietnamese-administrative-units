package vn.pmtn.vnadmin.normalization.admin;

/**
 * Administrative text found in user input and removed from the detail address.
 *
 * @param field    request field the text came from ({@code detailAddress} or {@code fullAddress})
 * @param rawStart start offset in that field's raw value
 * @param rawEnd   exclusive end offset in that field's raw value
 * @param era      era of the matched catalog unit, {@code null} when unknown
 */
public record AdminMention(
        String field,
        String text,
        int rawStart,
        int rawEnd,
        AdminUnitLevel level,
        AdminEra era,
        MentionStatus status,
        String matchedCode,
        String matchedName) {
}
