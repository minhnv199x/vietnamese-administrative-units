package vn.pmtn.vnadmin.normalization;

import vn.pmtn.vnadmin.normalization.rules.ComponentType;

/**
 * A normalized detail-address component.
 *
 * @param label             full component name ("Căn hộ"), empty when the value is self-describing ("Bệnh viện A")
 * @param text              label and value joined, as it appears in the normalized address
 * @param raw               the input substring this component came from
 * @param rawValue          the value part of {@code raw}, without the keyword ("20" in "số 20")
 * @param rawStart          start offset in the raw detail address
 * @param rawEnd            exclusive end offset in the raw detail address
 * @param inputIndex        position in the input, keeps the original order among components of the same type
 * @param structureStatus   optional slash-structure hint; null when not applicable
 */
public record RecognizedComponent(
        ComponentType type,
        String label,
        String value,
        String text,
        String raw,
        String rawValue,
        int rawStart,
        int rawEnd,
        ComponentSource source,
        int inputIndex,
        StructureStatus structureStatus) {

    public RecognizedComponent withStructureStatus(StructureStatus status) {
        return new RecognizedComponent(type, label, value, text, raw, rawValue, rawStart, rawEnd, source, inputIndex,
                status);
    }
}
