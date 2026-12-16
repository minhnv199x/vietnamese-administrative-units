package vn.pmtn.vnadmin.api;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeRequest;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse;
import vn.pmtn.vnadmin.normalization.service.AddressNormalizationService;

/** VADS 1.0 normalization of a user-entered detail address against the ward chosen in the dropdown. */
@RestController
@RequestMapping("/api/v1/addresses")
public class AddressNormalizationController {

    private final AddressNormalizationService service;

    public AddressNormalizationController(AddressNormalizationService service) {
        this.service = service;
    }

    @PostMapping("/normalize")
    public AddressNormalizeResponse normalize(@Valid @RequestBody AddressNormalizeRequest request) {
        return service.normalize(request);
    }
}
