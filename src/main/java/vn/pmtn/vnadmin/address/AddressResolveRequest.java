package vn.pmtn.vnadmin.address;

public record AddressResolveRequest(
        String provinceCode,
        String provinceName,
        String wardCode,
        String wardName,
        String rawAddress,
        String normalizedAddress,
        String normalizationVersion,
        boolean normalized) {
}
