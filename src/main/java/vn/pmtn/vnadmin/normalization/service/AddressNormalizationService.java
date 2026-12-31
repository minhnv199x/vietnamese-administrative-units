package vn.pmtn.vnadmin.normalization.service;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeRequest;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.ComponentItem;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.ComponentValue;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.AdministrativeInfo;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.MentionItem;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.PartialNormalized;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.SourceMetadata;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.UnresolvedItem;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.WarningItem;
import vn.pmtn.vnadmin.address.AddressAttachment;
import vn.pmtn.vnadmin.address.AddressLibraryService;
import vn.pmtn.vnadmin.building.BuildingAttachment;
import vn.pmtn.vnadmin.building.BuildingLibraryService;
import vn.pmtn.vnadmin.gis.WardBbox;
import vn.pmtn.vnadmin.gis.WardBboxLookup;
import vn.pmtn.vnadmin.normalization.NormalizationResult;
import vn.pmtn.vnadmin.normalization.NormalizationStatus;
import vn.pmtn.vnadmin.normalization.RecognizedComponent;
import vn.pmtn.vnadmin.normalization.VadsAddressNormalizer;
import vn.pmtn.vnadmin.normalization.VadsWarning;
import vn.pmtn.vnadmin.normalization.admin.AdminMention;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;

@Service
public class AddressNormalizationService {

    private static final Logger log = LoggerFactory.getLogger(AddressNormalizationService.class);

    static final String ENGINE = "vads-rule-based";
    static final String ADMIN_SOURCE = "WARD_CODE";
    static final String ADMIN_REFERENCE = "catalog:wards,provinces,legacy_units,ward_mappings";
    static final String CONTRACT_VERSION = "VADS-1.2.1";

    private final SelectedAdministrativeUnitResolver resolver;
    private final VadsAddressNormalizer normalizer;
    private final VadsRules rules;
    private final BuildingLibraryService buildingLibrary;
    private final AddressLibraryService addressLibrary;
    private final WardBboxLookup wardBboxLookup;

    public AddressNormalizationService(SelectedAdministrativeUnitResolver resolver, VadsAddressNormalizer normalizer,
                                       VadsRules rules, BuildingLibraryService buildingLibrary,
                                       AddressLibraryService addressLibrary) {
        this(resolver, normalizer, rules, buildingLibrary, addressLibrary, wardCode -> null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public AddressNormalizationService(SelectedAdministrativeUnitResolver resolver, VadsAddressNormalizer normalizer,
                                       VadsRules rules, BuildingLibraryService buildingLibrary,
                                       AddressLibraryService addressLibrary, WardBboxLookup wardBboxLookup) {
        this.resolver = resolver;
        this.normalizer = normalizer;
        this.rules = rules;
        this.buildingLibrary = buildingLibrary;
        this.addressLibrary = addressLibrary;
        this.wardBboxLookup = wardBboxLookup == null ? wardCode -> null : wardBboxLookup;
    }

    public AddressNormalizeResponse normalize(AddressNormalizeRequest request) {
        SelectedAdministrativeUnit selected = resolver.resolve(request.wardCode());
        NormalizationResult result = normalizer.normalize(request.detailAddress(), request.fullAddress(), selected);
        Map<RecognizedComponent, BuildingAttachment> buildings = Map.of();
        BuildingAttachment primary = null;
        try {
            buildings = retryOnLockConflict(() -> buildingLibrary.resolveAfterNormalize(result));
            Map<RecognizedComponent, BuildingAttachment> resolvedBuildings = buildings;
            primary = retryOnLockConflict(() -> buildingLibrary.selectPrimary(result, resolvedBuildings));
        } catch (RuntimeException ex) {
            // Building library is enrichment only — never fail the normalize contract.
            log.warn("Building library resolve failed; returning normalize without buildingId: {}", ex.toString());
        }
        AddressAttachment address = null;
        try {
            address = retryOnLockConflict(() -> addressLibrary.resolveAfterNormalize(result, rules.rulesVersion()));
            if (address != null && primary != null && primary.buildingId() != null) {
                Integer addressId = address.addressId();
                Integer buildingId = primary.buildingId();
                AddressAttachment linked = retryOnLockConflict(
                        () -> addressLibrary.attachBuilding(addressId, buildingId));
                if (linked != null) address = linked;
            }
        } catch (RuntimeException ex) {
            log.warn("Address lookup or building link failed, addressId={}",
                    address == null ? null : address.addressId(), ex);
        }
        // The component index has its own transaction. Retrying it must not repeat address usage updates.
        if (address != null && address.addressId() != null) {
            Integer addressId = address.addressId();
            var linkedComponents = buildings;
            try {
                retryOnLockConflict(() -> {
                    addressLibrary.saveComponents(addressId, result, linkedComponents);
                    return null;
                });
            } catch (RuntimeException ex) {
                log.warn("Could not update address_component for addressId={}", addressId, ex);
            }
        }
        if ((primary == null || primary.buildingId() == null)
                && address != null && address.buildingId() != null) {
            try {
                Integer linkedBuildingId = address.buildingId();
                BuildingAttachment linked = retryOnLockConflict(
                        () -> buildingLibrary.findAttachment(linkedBuildingId));
                if (linked != null) primary = linked;
            } catch (RuntimeException ex) {
                log.warn("Building library lookup failed for address.buildingId={}: {}",
                        address.buildingId(), ex.toString());
            }
        }
        return toResponse(result, buildings, primary, address);
    }

    AddressNormalizeResponse toResponse(NormalizationResult r) {
        return toResponse(r, Map.of(), null, null);
    }

    AddressNormalizeResponse toResponse(NormalizationResult r,
                                        Map<RecognizedComponent, BuildingAttachment> buildings) {
        return toResponse(r, buildings, buildingLibrary.selectPrimary(r, buildings), null);
    }

    AddressNormalizeResponse toResponse(NormalizationResult r,
                                        Map<RecognizedComponent, BuildingAttachment> buildings,
                                        BuildingAttachment primary) {
        return toResponse(r, buildings, primary, null);
    }

    AddressNormalizeResponse toResponse(NormalizationResult r,
                                        Map<RecognizedComponent, BuildingAttachment> buildings,
                                        BuildingAttachment primary,
                                        AddressAttachment address) {
        Map<RecognizedComponent, BuildingAttachment> safe =
                buildings == null ? Map.of() : buildings;
        List<ComponentItem> componentList = r.components().stream().map(c -> item(c, safe.get(c))).toList();
        Map<String, List<ComponentValue>> structured = buildComponents(r.components(), r.selected(), safe);
        List<WarningItem> warnings = r.warnings().stream().map(AddressNormalizationService::warning).toList();
        List<UnresolvedItem> unresolved = r.unresolved().stream()
                .map(u -> new UnresolvedItem(u.text(), u.rawStart(), u.rawEnd(), u.reason().name(),
                        u.candidateTypes().stream().map(Enum::name).toList()))
                .toList();

        boolean normalized = r.status() == NormalizationStatus.NORMALIZED;
        String rootNormalizedDetail = normalized ? r.normalizedDetailAddress() : null;
        String rootNormalizedFull = normalized ? r.normalizedAddress() : null;
        Map<String, List<ComponentValue>> rootComponents = normalized ? structured : null;
        AddressNormalizeResponse.SelectedAddress selectedAddress = toSelectedAddress(address, primary);
        AddressNormalizeResponse.SelectedLocation selectedLocation =
                AddressNormalizeResponse.SelectedLocation.of(selectedAddress, toSelectedWard(r.selected()));

        PartialNormalized partial = null;
        if (!normalized && r.hasTrustedPartial()) {
            partial = new PartialNormalized(r.trustedDetailAddress(), r.trustedAddress(),
                    buildComponents(r.components(), r.selected(), Map.of()));
        }

        return new AddressNormalizeResponse(
                r.rawDetailAddress(),
                r.rawFullAddress(),
                r.selected().wardCode(),
                r.status().name(),
                rootNormalizedDetail,
                rootNormalizedFull,
                rootComponents,
                selectedLocation,
                partial,
                warnings,
                CONTRACT_VERSION,
                UUID.randomUUID().toString(),
                new AdministrativeInfo(ADMIN_SOURCE, r.conversionStatus(), r.legacyAddress(),
                        r.mentions().stream().map(AddressNormalizationService::mention).toList()),
                new SourceMetadata(ENGINE, rules.rulesVersion(), rules.abbreviationsVersion(), ADMIN_REFERENCE),
                componentList,
                unresolved);
    }

    static Map<String, List<ComponentValue>> buildComponents(List<RecognizedComponent> recognized,
                                                             SelectedAdministrativeUnit sel,
                                                             Map<RecognizedComponent, BuildingAttachment> buildings) {
        Map<String, List<ComponentValue>> map = emptyComponentSchema();
        Map<RecognizedComponent, BuildingAttachment> safe =
                buildings == null ? new IdentityHashMap<>() : buildings;
        for (RecognizedComponent c : recognized) {
            String key = schemaKey(c.type());
            map.computeIfAbsent(key, k -> new ArrayList<>()).add(toValue(c, safe.get(c)));
        }
        map.put("ward", List.of(new ComponentValue(
                sel.wardFullName(),
                sel.wardFullName(),
                null,
                1.0,
                "VERIFIED",
                "WARD_CODE_MASTER")));
        map.put("province", List.of(new ComponentValue(
                sel.provinceFullName(),
                sel.provinceFullName(),
                null,
                1.0,
                "VERIFIED",
                "WARD_CODE_MASTER")));
        return map;
    }

    private static Map<String, List<ComponentValue>> emptyComponentSchema() {
        Map<String, List<ComponentValue>> map = new LinkedHashMap<>();
        for (String key : List.of(
                "unit", "room", "floor", "building", "subArea", "urbanArea", "industrialZone",
                "houseNumber", "alley", "hamlet", "street", "neighborhood", "ward", "district", "province",
                "country",
                "organization", "lane", "tower", "block", "villa", "townhouse", "plot", "landmark",
                "bed", "kiosk", "staircase", "residentialGroup", "residentialArea", "functionalZone",
                "kilometerMarker")) {
            map.put(key, new ArrayList<>());
        }
        return map;
    }

    private static String schemaKey(ComponentType type) {
        return switch (type) {
            case SUBDIVISION -> "subArea";
            case RESIDENTIAL_GROUP, RESIDENTIAL_AREA -> "neighborhood";
            case TOWER -> "building";
            default -> type.jsonKey();
        };
    }

    private static ComponentValue toValue(RecognizedComponent c, BuildingAttachment building) {
        return new ComponentValue(
                c.value(),
                c.value(),
                c.raw() != null ? c.raw() : c.text(),
                null,
                "RECOGNIZED",
                null,
                building == null ? null : building.buildingId(),
                building == null ? null : building.buildingStatus(),
                building == null ? null : building.locationStatus(),
                building == null ? null : building.locationSource(),
                building == null || building.latitude() == null ? null : building.latitude().doubleValue(),
                building == null || building.longitude() == null ? null : building.longitude().doubleValue(),
                building == null ? null : building.parentBuildingId(),
                BuildingLibraryService.buildingTypeOf(c, building));
    }

    private static AddressNormalizeResponse.SelectedBuilding toSelected(BuildingAttachment a) {
        if (a == null || a.buildingId() == null) return null;
        return new AddressNormalizeResponse.SelectedBuilding(
                a.buildingId(),
                a.name(),
                a.displayName(),
                a.buildingType(),
                a.buildingStatus(),
                a.locationStatus(),
                a.locationSource(),
                a.latitude() == null ? null : a.latitude().doubleValue(),
                a.longitude() == null ? null : a.longitude().doubleValue(),
                a.parentBuildingId());
    }

    private AddressNormalizeResponse.SelectedWard toSelectedWard(SelectedAdministrativeUnit selected) {
        if (selected == null || selected.wardCode() == null) {
            return null;
        }
        try {
            WardBbox bbox = wardBboxLookup.findByWardCode(selected.wardCode());
            if (bbox == null) {
                return null;
            }
            return new AddressNormalizeResponse.SelectedWard(bbox.bbox(), bbox.latitude(), bbox.longitude());
        } catch (RuntimeException ex) {
            log.warn("Ward GIS lookup failed for wardCode={}: {}", selected.wardCode(), ex.toString());
            return null;
        }
    }

    private static AddressNormalizeResponse.SelectedAddress toSelectedAddress(AddressAttachment a,
                                                                               BuildingAttachment building) {
        if (a == null || a.addressId() == null) return null;
        return new AddressNormalizeResponse.SelectedAddress(
                a.addressId(),
                a.locationStatus(),
                a.locationSource(),
                a.latitude() == null ? null : a.latitude().doubleValue(),
                a.longitude() == null ? null : a.longitude().doubleValue(),
                toSelected(building));
    }

    private static ComponentItem item(RecognizedComponent c, BuildingAttachment building) {
        String type = BuildingLibraryService.componentTypeOf(c, building);
        return new ComponentItem(type, c.label(), c.value(), c.text(), c.raw(), c.rawStart(), c.rawEnd(),
                c.source().name(),
                c.structureStatus() == null ? null : c.structureStatus().name(),
                building == null ? null : building.buildingId(),
                building == null ? null : building.parentBuildingId());
    }

    private static WarningItem warning(VadsWarning w) {
        return new WarningItem(
                w.code().name(),
                w.level().name(),
                w.text(),
                w.message(),
                w.reason(),
                w.blocksNormalized(),
                w.suggestedAction(),
                w.level().name(),
                w.field(),
                w.text());
    }

    private static MentionItem mention(AdminMention m) {
        return new MentionItem(m.field(), m.text(), m.rawStart(), m.rawEnd(),
                m.level() == null ? null : m.level().name(), m.era() == null ? null : m.era().name(),
                m.status().name(), m.matchedCode(), m.matchedName());
    }

    private static <T> T retryOnLockConflict(Supplier<T> action) {
        RuntimeException last = null;
        for (int attempt = 1; attempt <= 8; attempt++) {
            try {
                return action.get();
            } catch (RuntimeException ex) {
                last = ex;
                if (!isLockConflict(ex) || attempt == 8) {
                    throw ex;
                }
                try {
                    Thread.sleep(25L * attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw ex;
                }
            }
        }
        throw last;
    }

    static boolean isLockConflict(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof org.springframework.dao.CannotAcquireLockException
                    || current instanceof org.springframework.dao.PessimisticLockingFailureException
                    || current instanceof org.springframework.dao.DataIntegrityViolationException
                    || current instanceof org.springframework.dao.ConcurrencyFailureException
                    || current instanceof org.hibernate.AssertionFailure) {
                return true;
            }
            String message = current.getMessage();
            if (message != null && (message.contains("Deadlock")
                    || message.contains("try restarting transaction")
                    || message.contains("Duplicate entry")
                    || message.contains("Record has changed since last read")
                    || message.contains("don't flush the Session after an exception occurs"))) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
