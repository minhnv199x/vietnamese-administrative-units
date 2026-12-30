package vn.pmtn.vnadmin.address;

import java.util.List;
import org.springframework.stereotype.Service;
import vn.pmtn.vnadmin.address.entity.Address;
import vn.pmtn.vnadmin.address.entity.AddressAlias;
import vn.pmtn.vnadmin.normalization.NormalizationResult;
import vn.pmtn.vnadmin.normalization.NormalizationStatus;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;

/**
 * After VADS normalize: lookup/create an address identity for every request.
 * Match by raw hash or current normalized hash. Lat/long returned only when VERIFIED.
 */
@Service
public class AddressLibraryService {

    private final AddressLibraryStore store;

    public AddressLibraryService(AddressLibraryStore store) {
        this.store = store;
    }

    public AddressAttachment resolveAfterNormalize(NormalizationResult result, String normalizationVersion) {
        if (result == null || result.selected() == null) {
            return null;
        }
        SelectedAdministrativeUnit selected = result.selected();
        boolean normalized = result.status() == NormalizationStatus.NORMALIZED
                && result.normalizedDetailAddress() != null
                && !result.normalizedDetailAddress().isBlank();
        AddressAttachment attachment = resolve(new AddressResolveRequest(
                selected.provinceCode(),
                selected.provinceFullName(),
                selected.wardCode(),
                selected.wardFullName(),
                result.rawDetailAddress(),
                normalized ? result.normalizedDetailAddress() : null,
                normalizationVersion,
                normalized));
        if (normalized && attachment != null && attachment.addressId() != null) {
            Address address = store.findById(attachment.addressId());
            store.replaceComponents(address, result.components() == null ? List.of() : result.components());
        }
        return attachment;
    }

    public AddressAttachment resolve(AddressResolveRequest request) {
        if (request == null || isBlank(request.wardCode()) || isBlank(request.rawAddress())) {
            return null;
        }
        String ward = request.wardCode();
        String raw = request.rawAddress().trim();
        String rawHash = AddressHasher.rawHash(ward, raw);
        boolean hasNormalized = request.normalized() && !isBlank(request.normalizedAddress());
        String normalized = hasNormalized ? request.normalizedAddress().trim() : null;
        String normalizedHash = hasNormalized ? AddressHasher.normalizedHash(ward, normalized) : null;

        AddressAlias alias = store.findAlias(ward, rawHash);
        Address byRaw = alias == null ? null : store.findById(alias.getAddressId());
        Address byNorm = normalizedHash == null ? null : store.findByNormalizedHash(ward, normalizedHash);

        Address chosen;
        if (byRaw != null && byNorm != null && !byRaw.getId().equals(byNorm.getId())) {
            chosen = chooseConflict(byRaw, byNorm);
            if (alias != null && !chosen.getId().equals(alias.getAddressId())) {
                store.moveAlias(alias, chosen.getId());
            }
            if (chosen.getId().equals(byRaw.getId())) {
                maybeUpdateNormalized(chosen, normalized, normalizedHash, request.normalizationVersion(), byNorm);
            }
        } else if (byRaw != null) {
            chosen = byRaw;
            maybeUpdateNormalized(chosen, normalized, normalizedHash, request.normalizationVersion(), byNorm);
            store.ensureAlias(chosen, raw, rawHash);
        } else if (byNorm != null) {
            chosen = byNorm;
            store.ensureAlias(chosen, raw, rawHash);
        } else {
            chosen = store.create(request, rawHash, normalizedHash);
        }

        store.touchUsage(chosen);
        return AddressAttachment.from(chosen);
    }

    /** Overwrite the linked building with the latest resolve. Does not clear an existing link. */
    public AddressAttachment attachBuilding(Integer addressId, Integer buildingId) {
        if (addressId == null || buildingId == null) return null;
        Address address = store.findById(addressId);
        if (address == null) return null;
        if (!buildingId.equals(address.getBuildingId())) {
            store.updateBuildingId(address, buildingId);
        }
        return AddressAttachment.from(address);
    }

    static Address chooseConflict(Address byRaw, Address byNorm) {
        boolean rawVerified = "VERIFIED".equals(byRaw.getLocationStatus());
        boolean normVerified = "VERIFIED".equals(byNorm.getLocationStatus());
        if (normVerified && !rawVerified) {
            return byNorm;
        }
        return byRaw;
    }

    private void maybeUpdateNormalized(Address address, String normalized, String normalizedHash,
                                       String version, Address hashOwner) {
        if (normalized == null || normalizedHash == null) {
            return;
        }
        if (normalizedHash.equals(address.getNormalizedHash())) {
            return;
        }
        if (hashOwner != null && !hashOwner.getId().equals(address.getId())) {
            return;
        }
        store.updateNormalized(address, normalized, normalizedHash, version);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
