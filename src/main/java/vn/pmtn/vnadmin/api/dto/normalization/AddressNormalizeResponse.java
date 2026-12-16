package vn.pmtn.vnadmin.api.dto.normalization;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Map;

/**
 * @param components VADS schema keys; detail components map to {@link ComponentItem}, {@code ward}/{@code province}
 *                   to {@link AdminUnitItem}, {@code houseNumberRaw}/{@code postalCode}/{@code country} to strings
 */
public record AddressNormalizeResponse(
        String standard,
        String version,
        String rawDetailAddress,
        String rawFullAddress,
        String normalizedDetailAddress,
        String normalizedAddress,
        String status,
        Map<String, Object> components,
        List<ComponentItem> componentList,
        AdministrativeInfo administrative,
        List<WarningItem> warnings,
        List<UnresolvedItem> unresolvedComponents,
        SourceMetadata sourceMetadata) {

    /** {@code start}/{@code end}: {@code [start, end)} in {@code rawDetailAddress}. */
    public record ComponentItem(String type, String label, String value, String text, String raw, int start, int end,
                                String source,
                                @JsonInclude(JsonInclude.Include.NON_NULL) String structureStatus) {}

    public record AdminUnitItem(String code, String name, String fullName, String prefix) {}

    public record UnresolvedItem(String text, int start, int end, String reason, List<String> candidateTypes) {}

    public record WarningItem(String code, String level, String field, String text, String message) {}

    /** {@code start}/{@code end} refer to the raw value of {@code field}. */
    public record MentionItem(String field, String text, int start, int end, String level, String era, String status,
                              String matchedCode, String matchedName) {}

    public record AdministrativeInfo(String source, String conversionStatus, String legacyAddress,
                                     List<MentionItem> mentions) {}

    public record SourceMetadata(String engine, String rulesVersion, String abbreviationsVersion,
                                 String administrativeReference) {}
}
