package vn.pmtn.vnadmin.normalization;

import java.util.List;
import vn.pmtn.vnadmin.normalization.admin.AdminMention;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;

/**
 * @param components       recognized components in output order
 * @param conversionStatus {@code CONVERTED_BY_WARD_CODE} when legacy units were replaced, else {@code NOT_REQUIRED}
 * @param legacyAddress    legacy administrative text found in the input, {@code null} when none
 */
public record NormalizationResult(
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

    public static final String CONVERTED_BY_WARD_CODE = "CONVERTED_BY_WARD_CODE";
    public static final String NOT_REQUIRED = "NOT_REQUIRED";
}
