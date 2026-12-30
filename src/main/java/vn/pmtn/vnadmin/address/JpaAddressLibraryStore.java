package vn.pmtn.vnadmin.address;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.pmtn.vnadmin.address.entity.Address;
import vn.pmtn.vnadmin.address.entity.AddressAlias;
import vn.pmtn.vnadmin.address.entity.AddressComponent;
import vn.pmtn.vnadmin.address.repo.AddressAliasRepository;
import vn.pmtn.vnadmin.address.repo.AddressComponentRepository;
import vn.pmtn.vnadmin.address.repo.AddressRepository;
import vn.pmtn.vnadmin.normalization.RecognizedComponent;

@Component
public class JpaAddressLibraryStore implements AddressLibraryStore {

    private final AddressRepository addressRepository;
    private final AddressAliasRepository aliasRepository;
    private final AddressComponentRepository componentRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public JpaAddressLibraryStore(AddressRepository addressRepository, AddressAliasRepository aliasRepository,
                                  AddressComponentRepository componentRepository) {
        this.addressRepository = addressRepository;
        this.aliasRepository = aliasRepository;
        this.componentRepository = componentRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Address findById(Integer id) {
        if (id == null) return null;
        return addressRepository.findById(id).orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public AddressAlias findAlias(String wardCode, String rawHash) {
        return aliasRepository.findByWardCodeAndRawHash(wardCode, rawHash).orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public Address findByNormalizedHash(String wardCode, String normalizedHash) {
        if (normalizedHash == null) return null;
        return addressRepository.findByWardCodeAndNormalizedHash(wardCode, normalizedHash).orElse(null);
    }

    @Override
    @Transactional
    public Address create(AddressResolveRequest request, String rawHash, String normalizedHash) {
        AddressAlias existingAlias = findAlias(request.wardCode(), rawHash);
        if (existingAlias != null) {
            Address existing = findById(existingAlias.getAddressId());
            if (existing != null) return existing;
        }
        if (normalizedHash != null) {
            Address existing = findByNormalizedHash(request.wardCode(), normalizedHash);
            if (existing != null) {
                ensureAlias(existing, request.rawAddress().trim(), rawHash);
                return existing;
            }
        }

        Address address = new Address();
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
        address.setUsageCount(0);
        address.setCreatedAt(Instant.now());
        address.setUpdatedAt(Instant.now());
        Address saved = addressRepository.saveAndFlush(address);
        ensureAlias(saved, request.rawAddress().trim(), rawHash);
        return saved;
    }

    @Override
    @Transactional
    public void ensureAlias(Address address, String aliasRaw, String rawHash) {
        if (address == null || address.getId() == null) return;
        AddressAlias existing = findAlias(address.getWardCode(), rawHash);
        if (existing != null) {
            if (!address.getId().equals(existing.getAddressId())) {
                existing.setAddressId(address.getId());
                aliasRepository.save(existing);
            }
            return;
        }
        AddressAlias alias = new AddressAlias();
        alias.setAddressId(address.getId());
        alias.setWardCode(address.getWardCode());
        alias.setAliasRaw(aliasRaw);
        alias.setRawHash(rawHash);
        alias.setSource("API");
        alias.setCreatedAt(Instant.now());
        aliasRepository.saveAndFlush(alias);
    }

    @Override
    @Transactional
    public void moveAlias(AddressAlias alias, Integer addressId) {
        if (alias == null || addressId == null) return;
        alias.setAddressId(addressId);
        aliasRepository.save(alias);
    }

    @Override
    @Transactional
    public void updateNormalized(Address address, String normalizedAddress, String normalizedHash, String version) {
        address.setNormalizedAddress(normalizedAddress);
        address.setNormalizedHash(normalizedHash);
        address.setNormalizationVersion(version);
        address.setUpdatedAt(Instant.now());
        addressRepository.save(address);
    }

    @Override
    @Transactional
    public void updateBuildingId(Address address, Integer buildingId) {
        if (address == null || address.getId() == null) return;
        address.setBuildingId(buildingId);
        address.setUpdatedAt(Instant.now());
        addressRepository.save(address);
    }

    @Override
    @Transactional
    public void touchUsage(Address address) {
        address.setUsageCount(address.getUsageCount() + 1);
        address.setUpdatedAt(Instant.now());
        addressRepository.save(address);
    }

    @Override
    @Transactional
    public void replaceComponents(Address address, List<RecognizedComponent> components) {
        if (address == null || address.getId() == null) return;
        componentRepository.deleteByAddressId(address.getId());
        entityManager.flush();
        if (components == null) return;
        int seq = 0;
        for (RecognizedComponent component : components) {
            if (component == null || component.text() == null || component.text().isBlank()) continue;
            AddressComponent row = new AddressComponent();
            row.setAddressId(address.getId());
            row.setWardCode(address.getWardCode());
            row.setComponentType(component.type().name());
            row.setSeq(seq++);
            row.setLabel(component.label());
            row.setValue(component.value());
            row.setText(component.text().trim());
            componentRepository.save(row);
        }
    }
}
