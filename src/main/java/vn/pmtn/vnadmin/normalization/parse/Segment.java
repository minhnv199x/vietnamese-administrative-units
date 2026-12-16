package vn.pmtn.vnadmin.normalization.parse;

/**
 * A run of tokens: either an anchor with its value, or a free span without keyword.
 *
 * @param anchor       {@code null} for free spans
 * @param valueStart   first value token (equals {@code valueEnd} for glued abbreviations)
 * @param valueEnd     exclusive end of the value tokens
 * @param segmentStart the run begins the input or follows a separator
 */
public record Segment(AnchorMatch anchor, int valueStart, int valueEnd, boolean segmentStart) {

    public boolean isFree() {
        return anchor == null;
    }

    public int start() {
        return anchor != null ? anchor.start() : valueStart;
    }

    public int end() {
        return anchor != null ? Math.max(anchor.end(), valueEnd) : valueEnd;
    }
}
