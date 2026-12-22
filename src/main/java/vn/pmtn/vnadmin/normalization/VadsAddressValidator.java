package vn.pmtn.vnadmin.normalization;

import java.util.ArrayList;
import java.util.List;
import vn.pmtn.vnadmin.normalization.parse.RecognitionResult;
import vn.pmtn.vnadmin.normalization.parse.VadsComponentRecognizer;
import vn.pmtn.vnadmin.normalization.parse.VadsPatterns;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;

/** Structural checks on recognized components (VADS 10) and the resulting status. */
public class VadsAddressValidator {

    private static final String FIELD = VadsComponentRecognizer.FIELD;

    public record Validation(NormalizationStatus status, List<VadsWarning> warnings,
                             List<RecognizedComponent> components) {}

    public Validation validate(RecognitionResult result) {
        List<RecognizedComponent> components = result.components();
        List<VadsWarning> warnings = new ArrayList<>();

        if (components.isEmpty() && result.unresolved().isEmpty()) {
            warnings.add(VadsWarning.of(WarningCode.DETAIL_ADDRESS_EMPTY, FIELD, null));
            return new Validation(NormalizationStatus.UNRESOLVED, warnings, List.of());
        }

        DuplicateComponentResolver.Result duplicates = DuplicateComponentResolver.resolve(components);
        components = duplicates.components();
        warnings.addAll(duplicates.warnings());

        List<RecognizedComponent> enriched = new ArrayList<>(components.size());
        for (RecognizedComponent c : components) {
            boolean numbered = c.type() == ComponentType.HOUSE_NUMBER || c.type() == ComponentType.LANE
                    || c.type() == ComponentType.ALLEY;
            if (numbered && VadsPatterns.isMalformedNumber(c.value())) {
                warnings.add(VadsWarning.of(WarningCode.HOUSE_NUMBER_AMBIGUOUS, FIELD, c.raw()));
                enriched.add(c);
            } else if (numbered && c.value() != null && c.value().contains("/")) {
                enriched.add(c.withStructureStatus(StructureStatus.UNRESOLVED));
                warnings.add(VadsWarning.of(WarningCode.SLASH_STRUCTURE_UNRESOLVED, FIELD, c.raw()));
            } else {
                enriched.add(c);
            }
        }
        components = List.copyOf(enriched);

        if (result.unresolved().isEmpty() && components.size() == 1) {
            ComponentType only = components.get(0).type();
            if (only == ComponentType.HOUSE_NUMBER) {
                warnings.add(VadsWarning.of(WarningCode.HOUSE_NUMBER_AMBIGUOUS, FIELD, components.get(0).raw(),
                        "Chỉ có số nhà, không có đường/ngõ/thôn."));
            }
        }
        if (result.unresolved().isEmpty() && components.stream().allMatch(c -> c.type() == ComponentType.LANDMARK)) {
            warnings.add(VadsWarning.of(WarningCode.LANDMARK_ONLY, FIELD, null));
        }

        // Unresolved / bare house-number / landmark-only → candidate UNRESOLVED (partial still formatted).
        // StatusEvaluator also applies blocksNormalized (incl. LANDMARK_ONLY).
        boolean landmarkOnly = !components.isEmpty()
                && components.stream().allMatch(c -> c.type() == ComponentType.LANDMARK);
        NormalizationStatus status;
        if (components.isEmpty()) {
            status = NormalizationStatus.UNRESOLVED;
        } else if (!result.unresolved().isEmpty()
                || components.stream().allMatch(c -> c.type() == ComponentType.HOUSE_NUMBER)
                || landmarkOnly) {
            status = NormalizationStatus.UNRESOLVED;
        } else {
            status = NormalizationStatus.NORMALIZED;
        }
        return new Validation(status, warnings, components);
    }
}
