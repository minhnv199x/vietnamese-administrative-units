package vn.pmtn.vnadmin.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.pmtn.vnadmin.address.AddressAutocompleteService;
import vn.pmtn.vnadmin.api.dto.autocomplete.AddressAutocompleteResponse;

@RestController
@RequestMapping("/api/v1/addresses")
public class AddressAutocompleteController {

    private final AddressAutocompleteService service;

    public AddressAutocompleteController(AddressAutocompleteService service) {
        this.service = service;
    }

    @GetMapping("/autocomplete")
    public AddressAutocompleteResponse autocomplete(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer limit) {
        return service.autocomplete(q, limit);
    }
}
