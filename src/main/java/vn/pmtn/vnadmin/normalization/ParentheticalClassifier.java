package vn.pmtn.vnadmin.normalization;

import java.util.regex.Pattern;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/** Classifies parenthetical text into a side-content kind (plan v1.1 P0.2). */
public final class ParentheticalClassifier {

    private static final Pattern TIME = Pattern.compile(".*\\b\\d{1,2}[Hh]\\d{2}\\b.*");
    private static final Pattern ACCESS = Pattern.compile(
            ".*\\b(vao|qua|di qua|cong|sanh|bao ve|loi vao|loi)\\b.*");
    private static final Pattern LANDMARK_REL = Pattern.compile(
            ".*\\b(doi dien|gan|canh|phia sau|phia truoc|ke)\\b.*");
    private static final Pattern ALTERNATE = Pattern.compile(
            ".*\\b(ngo|ngach|hem|kiet|pho|duong|so|sn|nha)\\b.*");
    private static final Pattern FORMER = Pattern.compile(
            ".*(^|\\s)(moi|cu)(\\s|$).*|.*\\b\\d+\\s*cu\\b.*");

    private ParentheticalClassifier() {}

    public static SideContentKind classify(String note) {
        if (note == null || note.isBlank()) return SideContentKind.UNKNOWN_NOTE;
        String fold = VadsText.foldKey(note);
        if (TIME.matcher(fold).matches() || fold.contains("dong cua") || fold.contains("mo cua")
                || fold.contains("gio ")) {
            return SideContentKind.OPERATIONAL_NOTE;
        }
        if (ACCESS.matcher(fold).matches()) return SideContentKind.ACCESS_INFORMATION;
        if (LANDMARK_REL.matcher(fold).matches()) return SideContentKind.LANDMARK_RELATION;
        if (FORMER.matcher(fold).matches() && note.length() <= 24) return SideContentKind.FORMER_ADDRESS;
        if (ALTERNATE.matcher(fold).matches()) return SideContentKind.ALTERNATE_ADDRESS;
        if (FORMER.matcher(fold).matches()) return SideContentKind.FORMER_ADDRESS;
        return SideContentKind.UNKNOWN_NOTE;
    }
}
