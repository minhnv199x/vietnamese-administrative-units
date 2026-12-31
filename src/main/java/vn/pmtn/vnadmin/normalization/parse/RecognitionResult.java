package vn.pmtn.vnadmin.normalization.parse;

import java.util.List;
import vn.pmtn.vnadmin.normalization.RecognizedComponent;
import vn.pmtn.vnadmin.normalization.SideContent;
import vn.pmtn.vnadmin.normalization.UnresolvedComponent;
import vn.pmtn.vnadmin.normalization.VadsWarning;

/** Components in input order, verbatim leftovers and recognition warnings. */
public record RecognitionResult(List<RecognizedComponent> components, List<UnresolvedComponent> unresolved,
                                List<VadsWarning> warnings, List<SideContent> sideContents) {
    public RecognitionResult(List<RecognizedComponent> components, List<UnresolvedComponent> unresolved,
                             List<VadsWarning> warnings) {
        this(components, unresolved, warnings, List.of());
    }
}
