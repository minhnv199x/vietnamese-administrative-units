package vn.pmtn.vnadmin.normalization.text;

/** Folded text plus its mark signature; see {@link VadsText#marks(String)}. */
public record TextForm(String fold, String marks) {

    public enum Match { NONE, EXACT, FOLD_ONLY }

    /** Compares an input word ({@code this}) to a dictionary word. Unaccented input matches accented entries loosely. */
    public Match matchAgainst(TextForm dictionary) {
        if (!fold.equals(dictionary.fold)) return Match.NONE;
        if (marks.equals(dictionary.marks)) return Match.EXACT;
        return marks.isEmpty() ? Match.FOLD_ONLY : Match.NONE;
    }

    public String signature() {
        return fold + "|" + marks;
    }
}
