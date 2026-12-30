package vn.pmtn.vnadmin.address;

/** Distinct component hit used by autocomplete. */
public record ComponentSuggestion(
        String componentType,
        String text,
        String value,
        String wardCode,
        String wardName,
        String provinceName,
        long usageCount) {
}
