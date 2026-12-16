package vn.pmtn.vnadmin.api.dto.normalization;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddressNormalizeRequest(
        @NotBlank @Size(max = 500) String detailAddress,
        @NotBlank @Size(max = 1000) String fullAddress,
        @NotBlank String wardCode) {
}
