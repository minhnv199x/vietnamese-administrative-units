package vn.pmtn.vnadmin.api.dto.normalization;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Map;

/**
 * VADS normalize response (field names aligned with request {@code detailAddress}/{@code fullAddress}/{@code wardCode}).
 * <p>For {@code UNRESOLVED}, root {@code normalizedDetailAddress}/{@code normalizedFullAddress}/{@code components}
 * are null; trusted partial data lives only under {@link #partialNormalized()}.
 * <ul>
 *   <li>{@code normalizedDetailAddress} — detail only (no ward/province)</li>
 *   <li>{@code normalizedFullAddress} — detail + ward + province from {@code wardCode}</li>
 * </ul>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AddressNormalizeResponse(
        String rawDetailAddress,
        String rawFullAddress,
        String wardCode,
        String status,
        String normalizedDetailAddress,
        String normalizedFullAddress,
        Map<String, List<ComponentValue>> components,
        SelectedBuilding selectedBuilding,
        PartialNormalized partialNormalized,
        List<WarningItem> warnings,
        String normalizationVersion,
        String traceId,
        AdministrativeInfo administrative,
        SourceMetadata sourceMetadata,
        /** Legacy flat list for debugging / gradual migration. */
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<ComponentItem> componentList,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<UnresolvedItem> unresolvedComponents) {

    public record ComponentValue(
            String value,
            String normalizedValue,
            String sourceText,
            @JsonInclude(JsonInclude.Include.NON_NULL) Double confidence,
            String verificationStatus,
            @JsonInclude(JsonInclude.Include.NON_NULL) String source,
            @JsonInclude(JsonInclude.Include.NON_NULL) Integer buildingId,
            @JsonInclude(JsonInclude.Include.NON_NULL) String buildingStatus,
            @JsonInclude(JsonInclude.Include.NON_NULL) String locationStatus,
            @JsonInclude(JsonInclude.Include.NON_NULL) String locationSource,
            @JsonInclude(JsonInclude.Include.NON_NULL) Double latitude,
            @JsonInclude(JsonInclude.Include.NON_NULL) Double longitude,
            @JsonInclude(JsonInclude.Include.NON_NULL) Integer parentBuildingId) {

        /** Backward-compatible constructor for callers that do not attach building library data. */
        public ComponentValue(String value, String normalizedValue, String sourceText, Double confidence,
                              String verificationStatus, String source) {
            this(value, normalizedValue, sourceText, confidence, verificationStatus, source,
                    null, null, null, null, null, null, null);
        }

        /** Building library attachment without parent (tests / older call sites). */
        public ComponentValue(String value, String normalizedValue, String sourceText, Double confidence,
                              String verificationStatus, String source,
                              Integer buildingId, String buildingStatus, String locationStatus,
                              String locationSource, Double latitude, Double longitude) {
            this(value, normalizedValue, sourceText, confidence, verificationStatus, source,
                    buildingId, buildingStatus, locationStatus, locationSource, latitude, longitude, null);
        }
    }

    /**
     * The single building chosen for navigation / appointment snapshot.
     * {@code latitude}/{@code longitude} are set only when {@code locationStatus=VERIFIED}.
     */
    public record SelectedBuilding(
            Integer buildingId,
            String name,
            String displayName,
            String buildingType,
            String buildingStatus,
            String locationStatus,
            @JsonInclude(JsonInclude.Include.NON_NULL) String locationSource,
            @JsonInclude(JsonInclude.Include.NON_NULL) Double latitude,
            @JsonInclude(JsonInclude.Include.NON_NULL) Double longitude,
            @JsonInclude(JsonInclude.Include.NON_NULL) Integer parentBuildingId) {}

    public record PartialNormalized(
            String normalizedDetailAddress,
            String normalizedFullAddress,
            Map<String, List<ComponentValue>> components) {}

    /** {@code start}/{@code end}: {@code [start, end)} in raw detail. */
    public record ComponentItem(String type, String label, String value, String text, String raw, int start, int end,
                                String source,
                                @JsonInclude(JsonInclude.Include.NON_NULL) String structureStatus) {}

    public record AdminUnitItem(String code, String name, String fullName, String prefix) {}

    public record UnresolvedItem(String text, int start, int end, String reason, List<String> candidateTypes) {}

    public record WarningItem(
            String code,
            String severity,
            String sourceText,
            String message,
            String reason,
            boolean blocksNormalized,
            String suggestedAction,
            /** Legacy field name. */
            @JsonInclude(JsonInclude.Include.NON_NULL) String level,
            @JsonInclude(JsonInclude.Include.NON_NULL) String field,
            @JsonInclude(JsonInclude.Include.NON_NULL) String text) {}

    public record MentionItem(String field, String text, int start, int end, String level, String era, String status,
                              String matchedCode, String matchedName) {}

    public record AdministrativeInfo(String source, String conversionStatus, String legacyAddress,
                                     List<MentionItem> mentions) {}

    public record SourceMetadata(String engine, String rulesVersion, String abbreviationsVersion,
                                 String administrativeReference) {}
}
