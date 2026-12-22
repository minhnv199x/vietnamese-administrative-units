package vn.pmtn.vnadmin.normalization.admin;

import java.util.List;
import vn.pmtn.vnadmin.normalization.RemovedContent;
import vn.pmtn.vnadmin.normalization.SideContent;
import vn.pmtn.vnadmin.normalization.text.PreprocessedText;
import vn.pmtn.vnadmin.normalization.text.Token;

/** Tokens of one input with administrative mentions / parenthetical notes flagged as removed. */
public record SanitizedInput(PreprocessedText text, List<Token> tokens, boolean[] removed, List<AdminMention> mentions,
                             List<String> strippedNotes, List<String> strippedNoise,
                             List<RemovedContent> removedContent, List<SideContent> sideContents) {

    public SanitizedInput(PreprocessedText text, List<Token> tokens, boolean[] removed, List<AdminMention> mentions) {
        this(text, tokens, removed, mentions, List.of(), List.of(), List.of(), List.of());
    }

    public SanitizedInput(PreprocessedText text, List<Token> tokens, boolean[] removed, List<AdminMention> mentions,
                          List<String> strippedNotes) {
        this(text, tokens, removed, mentions, strippedNotes, List.of(), List.of(), List.of());
    }

    public SanitizedInput(PreprocessedText text, List<Token> tokens, boolean[] removed, List<AdminMention> mentions,
                          List<String> strippedNotes, List<String> strippedNoise) {
        this(text, tokens, removed, mentions, strippedNotes, strippedNoise, List.of(), List.of());
    }

    public SanitizedInput(PreprocessedText text, List<Token> tokens, boolean[] removed, List<AdminMention> mentions,
                          List<String> strippedNotes, List<String> strippedNoise, List<RemovedContent> removedContent) {
        this(text, tokens, removed, mentions, strippedNotes, strippedNoise, removedContent, List.of());
    }

    /** Folded remaining words, for comparing the detail part of two inputs. */
    public String remainingKey() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tokens.size(); i++) {
            Token t = tokens.get(i);
            if (removed[i] || t.separator()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(AdminNameKeys.lookupKey(t.text()));
        }
        return sb.toString().replaceAll("\\s+", " ").trim();
    }

    public boolean hasRemainingWords() {
        for (int i = 0; i < tokens.size(); i++) {
            if (!removed[i] && !tokens.get(i).separator()) return true;
        }
        return false;
    }
}
