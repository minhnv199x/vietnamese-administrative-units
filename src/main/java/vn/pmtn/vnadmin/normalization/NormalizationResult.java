package vn.pmtn.vnadmin.normalization;

import java.util.List;
import vn.pmtn.vnadmin.normalization.admin.AdminMention;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;

/**
 * @param components            recognized components in output order
 * @param trustedDetailAddress  detail built from recognized components only (for partialNormalized)
 * @param trustedAddress        trustedDetail + ward + province from wardCode
 * @param conversionStatus      {@code CONVERTED_BY_WARD_CODE} when legacy units were replaced, else {@code NOT_REQUIRED}
 * @param legacyAddress         legacy administrative text found in the input, {@code null} when none
 * @param ruleTrace             minimal decision audit; not mapped to the public API yet
 * @param removedContent        ledger of intentionally stripped text
 * @param sideContents          non-primary spans (internal); public API uses NON_ADDRESS_CONTENT warnings
 */
public record NormalizationResult(
        String rawDetailAddress,
        String rawFullAddress,
        String normalizedDetailAddress,
        String normalizedAddress,
        String trustedDetailAddress,
        String trustedAddress,
        NormalizationStatus status,
        List<RecognizedComponent> components,
        List<UnresolvedComponent> unresolved,
        List<VadsWarning> warnings,
        SelectedAdministrativeUnit selected,
        List<AdminMention> mentions,
        String conversionStatus,
        String legacyAddress,
        List<RuleTraceEvent> ruleTrace,
        List<RemovedContent> removedContent,
        List<SideContent> sideContents) {

    public static final String CONVERTED_BY_WARD_CODE = "CONVERTED_BY_WARD_CODE";
    public static final String NOT_REQUIRED = "NOT_REQUIRED";

    /** Backward-compatible constructor used by older call sites / tests. */
    public NormalizationResult(
            String rawDetailAddress,
            String rawFullAddress,
            String normalizedDetailAddress,
            String normalizedAddress,
            NormalizationStatus status,
            List<RecognizedComponent> components,
            List<UnresolvedComponent> unresolved,
            List<VadsWarning> warnings,
            SelectedAdministrativeUnit selected,
            List<AdminMention> mentions,
            String conversionStatus,
            String legacyAddress) {
        this(rawDetailAddress, rawFullAddress, normalizedDetailAddress, normalizedAddress, normalizedDetailAddress,
                normalizedAddress, status, components, unresolved, warnings, selected, mentions, conversionStatus,
                legacyAddress, List.of(), List.of(), List.of());
    }

    public NormalizationResult(
            String rawDetailAddress,
            String rawFullAddress,
            String normalizedDetailAddress,
            String normalizedAddress,
            NormalizationStatus status,
            List<RecognizedComponent> components,
            List<UnresolvedComponent> unresolved,
            List<VadsWarning> warnings,
            SelectedAdministrativeUnit selected,
            List<AdminMention> mentions,
            String conversionStatus,
            String legacyAddress,
            List<RuleTraceEvent> ruleTrace) {
        this(rawDetailAddress, rawFullAddress, normalizedDetailAddress, normalizedAddress, normalizedDetailAddress,
                normalizedAddress, status, components, unresolved, warnings, selected, mentions, conversionStatus,
                legacyAddress, ruleTrace, List.of(), List.of());
    }

    public NormalizationResult(
            String rawDetailAddress,
            String rawFullAddress,
            String normalizedDetailAddress,
            String normalizedAddress,
            NormalizationStatus status,
            List<RecognizedComponent> components,
            List<UnresolvedComponent> unresolved,
            List<VadsWarning> warnings,
            SelectedAdministrativeUnit selected,
            List<AdminMention> mentions,
            String conversionStatus,
            String legacyAddress,
            List<RuleTraceEvent> ruleTrace,
            List<RemovedContent> removedContent) {
        this(rawDetailAddress, rawFullAddress, normalizedDetailAddress, normalizedAddress, normalizedDetailAddress,
                normalizedAddress, status, components, unresolved, warnings, selected, mentions, conversionStatus,
                legacyAddress, ruleTrace, removedContent, List.of());
    }

    public NormalizationResult(
            String rawDetailAddress,
            String rawFullAddress,
            String normalizedDetailAddress,
            String normalizedAddress,
            NormalizationStatus status,
            List<RecognizedComponent> components,
            List<UnresolvedComponent> unresolved,
            List<VadsWarning> warnings,
            SelectedAdministrativeUnit selected,
            List<AdminMention> mentions,
            String conversionStatus,
            String legacyAddress,
            List<RuleTraceEvent> ruleTrace,
            List<RemovedContent> removedContent,
            List<SideContent> sideContents) {
        this(rawDetailAddress, rawFullAddress, normalizedDetailAddress, normalizedAddress, normalizedDetailAddress,
                normalizedAddress, status, components, unresolved, warnings, selected, mentions, conversionStatus,
                legacyAddress, ruleTrace, removedContent, sideContents);
    }

    public boolean hasTrustedPartial() {
        return trustedDetailAddress != null && !trustedDetailAddress.isBlank() && components != null
                && !components.isEmpty();
    }
}
