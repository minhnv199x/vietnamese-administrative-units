package vn.pmtn.vnadmin.normalization.text;

/** Cleaned text plus, for every character, the {@code [start, end)} range it came from in the raw input. */
public final class PreprocessedText {

    private final String raw;
    private final String text;
    private final int[] rawStarts;
    private final int[] rawEnds;

    PreprocessedText(String raw, String text, int[] rawStarts, int[] rawEnds) {
        this.raw = raw;
        this.text = text;
        this.rawStarts = rawStarts;
        this.rawEnds = rawEnds;
    }

    public String raw() { return raw; }
    public String text() { return text; }

    public int rawStart(int index) {
        if (text.isEmpty()) return 0;
        return index >= rawStarts.length ? rawEnds[rawEnds.length - 1] : rawStarts[index];
    }

    public int rawEnd(int endExclusive) {
        if (endExclusive <= 0 || text.isEmpty()) return rawStart(0);
        return rawEnds[Math.min(endExclusive, rawEnds.length) - 1];
    }

    /** Raw input covered by the cleaned range {@code [start, end)}. */
    public String rawSlice(int start, int end) {
        return raw.substring(rawStart(start), rawEnd(end));
    }
}
