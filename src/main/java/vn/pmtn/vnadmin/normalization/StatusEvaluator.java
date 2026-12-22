package vn.pmtn.vnadmin.normalization;

import java.util.List;

/**
 * Sole authority for final {@link NormalizationStatus} (plan v1.2.1 §6).
 * Any warning with {@code blocksNormalized=true} yields {@link NormalizationStatus#UNRESOLVED}.
 */
public final class StatusEvaluator {

    private StatusEvaluator() {}

    public static NormalizationStatus evaluate(NormalizationStatus candidate, List<VadsWarning> warnings) {
        if (hasBlocking(warnings)) {
            return NormalizationStatus.UNRESOLVED;
        }
        if (candidate == null) {
            return NormalizationStatus.UNRESOLVED;
        }
        return candidate;
    }

    public static boolean hasBlocking(List<VadsWarning> warnings) {
        if (warnings == null) return false;
        for (VadsWarning w : warnings) {
            if (w != null && w.blocksNormalized()) return true;
        }
        return false;
    }

    public static boolean isBlocking(WarningCode code) {
        return code != null && code.blocksNormalized();
    }
}
