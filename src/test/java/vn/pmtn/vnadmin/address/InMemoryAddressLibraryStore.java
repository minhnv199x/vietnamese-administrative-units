package vn.pmtn.vnadmin.address;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import vn.pmtn.vnadmin.address.entity.Address;
import vn.pmtn.vnadmin.address.entity.AddressAlias;
import vn.pmtn.vnadmin.address.entity.AddressComponent;
import vn.pmtn.vnadmin.normalization.RecognizedComponent;

/** In-memory store for unit tests (no MariaDB). */
public class InMemoryAddressLibraryStore implements AddressLibraryStore {

    private final AtomicInteger addressSeq = new AtomicInteger(1);
    private final AtomicInteger aliasSeq = new AtomicInteger(1);
    private final Map<Integer, Address> addresses = new LinkedHashMap<>();
    private final Map<Integer, AddressAlias> aliases = new LinkedHashMap<>();
    private final List<AddressComponent> components = new ArrayList<>();
    private final AtomicInteger componentSeq = new AtomicInteger(1);

    public Map<Integer, Address> addresses() {
        return addresses;
    }

    public Map<Integer, AddressAlias> aliases() {
        return aliases;
    }

    public List<AddressComponent> components() {
        return components;
    }

    public AddressAlias findAlias(String wardCode, String rawHash) {
        return aliases.values().stream()
                .filter(a -> wardCode.equals(a.getWardCode()) && rawHash.equals(a.getRawHash()))
                .findFirst()
                .orElse(null);
    }

    public void markVerified(Integer addressId, double lat, double lon) {
        Address address = addresses.get(addressId);
        address.setLatitude(BigDecimal.valueOf(lat));
        address.setLongitude(BigDecimal.valueOf(lon));
        address.setLocationStatus("VERIFIED");
        address.setLocationSource("CHECKIN");
        address.setLocationConfirmCount(1);
    }

    public void markPending(Integer addressId, double lat, double lon) {
        Address address = addresses.get(addressId);
        address.setLatitude(BigDecimal.valueOf(lat));
        address.setLongitude(BigDecimal.valueOf(lon));
        address.setLocationStatus("PENDING");
        address.setLocationSource("PHOTON");
    }

    @Override
    public Address findById(Integer id) {
        return id == null ? null : addresses.get(id);
    }

    @Override
    public Address findByNormalizedHash(String wardCode, String normalizedHash) {
        if (normalizedHash == null) return null;
        return addresses.values().stream()
                .filter(a -> wardCode.equals(a.getWardCode()) && normalizedHash.equals(a.getNormalizedHash()))
                .findFirst()
                .orElse(null);
    }

    @Override
    public Address create(AddressResolveRequest request, String rawHash, String normalizedHash) {
        Address address = new Address();
        address.setId(addressSeq.getAndIncrement());
        address.setProvinceCode(request.provinceCode());
        address.setProvinceName(request.provinceName());
        address.setWardCode(request.wardCode());
        address.setWardName(request.wardName());
        address.setRawAddress(request.rawAddress().trim());
        if (normalizedHash != null) {
            address.setNormalizedAddress(request.normalizedAddress().trim());
            address.setNormalizedHash(normalizedHash);
            address.setNormalizationVersion(request.normalizationVersion());
        }
        address.setLocationStatus("EMPTY");
        address.setCreatedSource("API");
        address.setCreatedAt(Instant.now());
        address.setUpdatedAt(Instant.now());
        addresses.put(address.getId(), address);
        ensureAlias(address, request.rawAddress().trim(), rawHash);
        return address;
    }

    @Override
    public void ensureAlias(Address address, String aliasRaw, String rawHash) {
        AddressAlias existing = findAlias(address.getWardCode(), rawHash);
        if (existing != null) {
            existing.setAddressId(address.getId());
            return;
        }
        AddressAlias alias = new AddressAlias();
        alias.setId(aliasSeq.getAndIncrement());
        alias.setAddressId(address.getId());
        alias.setWardCode(address.getWardCode());
        alias.setAliasRaw(aliasRaw);
        alias.setRawHash(rawHash);
        alias.setSource("API");
        alias.setCreatedAt(Instant.now());
        aliases.put(alias.getId(), alias);
    }

    @Override
    public void moveAlias(AddressAlias alias, Integer addressId) {
        alias.setAddressId(addressId);
    }

    @Override
    public void updateNormalized(Address address, String normalizedAddress, String normalizedHash, String version) {
        address.setNormalizedAddress(normalizedAddress);
        address.setNormalizedHash(normalizedHash);
        address.setNormalizationVersion(version);
        address.setUpdatedAt(Instant.now());
    }

    @Override
    public void updateBuildingId(Address address, Integer buildingId) {
        if (address == null) return;
        address.setBuildingId(buildingId);
        address.setUpdatedAt(Instant.now());
    }

    @Override
    public void touchUsage(Address address) {
        address.setUsageCount(address.getUsageCount() + 1);
        address.setUpdatedAt(Instant.now());
    }

    @Override
    public void replaceComponents(Address address, List<RecognizedComponent> recognized) {
        if (address == null || address.getId() == null) return;
        components.removeIf(c -> address.getId().equals(c.getAddressId()));
        if (recognized == null) return;
        int seq = 0;
        for (RecognizedComponent component : recognized) {
            if (component == null || component.text() == null || component.text().isBlank()) continue;
            AddressComponent row = new AddressComponent();
            row.setId(componentSeq.getAndIncrement());
            row.setAddressId(address.getId());
            row.setWardCode(address.getWardCode());
            row.setComponentType(component.type().name());
            row.setSeq(seq++);
            row.setLabel(component.label());
            row.setValue(component.value());
            row.setText(component.text().trim());
            components.add(row);
        }
    }
}
