package vn.pmtn.vnadmin.normalization;

import java.util.List;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;

/**
 * Input kept verbatim because its type or boundaries could not be determined (VADS 7.5, 11.3).
 *
 * @param text        the input text, whitespace-normalized but otherwise unchanged
 * @param afterType   type of the last recognized component before it; the formatter keeps it right after that one
 */
public record UnresolvedComponent(
        String text,
        int rawStart,
        int rawEnd,
        WarningCode reason,
        List<ComponentType> candidateTypes,
        ComponentType afterType,
        int inputIndex) {
}
