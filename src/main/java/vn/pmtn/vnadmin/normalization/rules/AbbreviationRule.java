package vn.pmtn.vnadmin.normalization.rules;

import java.util.List;
import vn.pmtn.vnadmin.normalization.text.TextForm;

/** An abbreviation and its context-dependent senses; no matching sense means the abbreviation stays unresolved. */
public record AbbreviationRule(String abbr, TextForm form, List<AbbreviationSense> senses, List<String> ambiguousWith) {

    public boolean hasGluedSense() {
        return senses.stream().anyMatch(s -> s.when() == SenseCondition.GLUED_CODE);
    }

    public boolean isSingleLetter() {
        return form.fold().length() == 1;
    }
}
