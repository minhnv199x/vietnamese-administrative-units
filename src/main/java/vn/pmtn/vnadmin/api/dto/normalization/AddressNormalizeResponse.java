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
        SelectedLocation selectedLocation,
        PartialNormalized partialNormalized,
        List<WarningItem> warnings,
        String normalizationVersion,
        String traceId,
        AdministrativeInfo administrative,
        SourceMetadata sourceMetadata,
        /** Ordered components with library types and per-component building links. */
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
            @JsonInclude(JsonInclude.Include.NON_NULL) Integer parentBuildingId,
            @JsonInclude(JsonInclude.Include.NON_NULL) String buildingType) {

        /** Backward-compatible constructor for callers that do not attach building library data. */
        public ComponentValue(String value, String normalizedValue, String sourceText, Double confidence,
                              String verificationStatus, String source) {
            this(value, normalizedValue, sourceText, confidence, verificationStatus, source,
                    null, null, null, null, null, null, null, null);
        }

        /** Building library attachment without parent (tests / older call sites). */
        public ComponentValue(String value, String normalizedValue, String sourceText, Double confidence,
                              String verificationStatus, String source,
                              Integer buildingId, String buildingStatus, String locationStatus,
                              String locationSource, Double latitude, Double longitude) {
            this(value, normalizedValue, sourceText, confidence, verificationStatus, source,
                    buildingId, buildingStatus, locationStatus, locationSource, latitude, longitude, null, null);
        }
    }

    /**
     * Destination identity for navigation / appointment snapshot.
     * {@code address} is always present when the address library succeeds.
     * Linked building, if any, lives under {@code address.building}.
     * {@code ward} carries the selected ward bbox and bbox center from {@code gis_wards}.
     */
    public record SelectedLocation(
            @JsonInclude(JsonInclude.Include.ALWAYS) SelectedAddress address,
            @JsonInclude(JsonInclude.Include.ALWAYS) SelectedWard ward) {

        public static SelectedLocation of(SelectedAddress address) {
            return of(address, null);
        }

        public static SelectedLocation of(SelectedAddress address, SelectedWard ward) {
            return address == null && ward == null ? null : new SelectedLocation(address, ward);
        }
    }

    /** Ward GIS snapshot for the request {@code wardCode}. */
    public record SelectedWard(
            String bbox,
            Double latitude,
            Double longitude) {}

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

    /**
     * Address identity for every normalize request.
     * {@code building} is the linked building when present; otherwise {@code null}.
     * {@code latitude}/{@code longitude} are set only when {@code locationStatus=VERIFIED}.
     */
    public record SelectedAddress(
            Integer addressId,
            String locationStatus,
            @JsonInclude(JsonInclude.Include.NON_NULL) String locationSource,
            @JsonInclude(JsonInclude.Include.NON_NULL) Double latitude,
            @JsonInclude(JsonInclude.Include.NON_NULL) Double longitude,
            @JsonInclude(JsonInclude.Include.ALWAYS) SelectedBuilding building) {}

    public record PartialNormalized(
            String normalizedDetailAddress,
            String normalizedFullAddress,
            Map<String, List<ComponentValue>> components) {}

    /** {@code start}/{@code end}: {@code [start, end)} in raw detail. */
    public record ComponentItem(String type, String label, String value, String text, String raw, int start, int end,
                                String source,
                                @JsonInclude(JsonInclude.Include.NON_NULL) String structureStatus,
                                @JsonInclude(JsonInclude.Include.NON_NULL) Integer buildingId,
                                @JsonInclude(JsonInclude.Include.NON_NULL) Integer parentBuildingId) {}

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
