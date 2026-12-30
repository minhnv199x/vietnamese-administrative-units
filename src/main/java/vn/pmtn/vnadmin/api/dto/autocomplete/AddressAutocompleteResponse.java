package vn.pmtn.vnadmin.api.dto.autocomplete;

import java.util.List;

public record AddressAutocompleteResponse(
        String query,
        List<Suggestion> suggestions) {

    public record Suggestion(
            String label,
            String detailAddress,
            String fullAddress,
            String wardCode,
            String source) {}
}
