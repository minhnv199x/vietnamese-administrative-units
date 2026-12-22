package vn.pmtn.vnadmin.normalization.service;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import vn.pmtn.vnadmin.building.BuildingAttachment;
import vn.pmtn.vnadmin.building.BuildingLibraryService;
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

    public AddressNormalizationService(SelectedAdministrativeUnitResolver resolver, VadsAddressNormalizer normalizer,
                                       VadsRules rules, BuildingLibraryService buildingLibrary) {
        this.resolver = resolver;
        this.normalizer = normalizer;
        this.rules = rules;
        this.buildingLibrary = buildingLibrary;
    }

    public AddressNormalizeResponse normalize(AddressNormalizeRequest request) {
        SelectedAdministrativeUnit selected = resolver.resolve(request.wardCode());
        NormalizationResult result = normalizer.normalize(request.detailAddress(), request.fullAddress(), selected);
        Map<RecognizedComponent, BuildingAttachment> buildings = Map.of();
        BuildingAttachment primary = null;
        try {
            buildings = buildingLibrary.resolveAfterNormalize(result);
            primary = buildingLibrary.selectPrimary(result, buildings);
        } catch (RuntimeException ex) {
            // Building library is enrichment only — never fail the normalize contract.
            log.warn("Building library resolve failed; returning normalize without buildingId: {}", ex.toString());
        }
        return toResponse(result, buildings, primary);
    }

    AddressNormalizeResponse toResponse(NormalizationResult r) {
        return toResponse(r, Map.of(), null);
    }

    AddressNormalizeResponse toResponse(NormalizationResult r,
                                        Map<RecognizedComponent, BuildingAttachment> buildings) {
        return toResponse(r, buildings, buildingLibrary.selectPrimary(r, buildings));
    }

    AddressNormalizeResponse toResponse(NormalizationResult r,
                                        Map<RecognizedComponent, BuildingAttachment> buildings,
                                        BuildingAttachment primary) {
        Map<RecognizedComponent, BuildingAttachment> safe =
                buildings == null ? Map.of() : buildings;
        List<ComponentItem> componentList = r.components().stream().map(AddressNormalizationService::item).toList();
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
        AddressNormalizeResponse.SelectedBuilding selectedBuilding =
                normalized ? toSelected(primary) : null;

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
                selectedBuilding,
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
        if (building == null) {
            return new ComponentValue(
                    c.value(),
                    c.value(),
                    c.raw() != null ? c.raw() : c.text(),
                    null,
                    "RECOGNIZED",
                    null);
        }
        return new ComponentValue(
                c.value(),
                c.value(),
                c.raw() != null ? c.raw() : c.text(),
                null,
                "RECOGNIZED",
                null,
                building.buildingId(),
                building.buildingStatus(),
                building.locationStatus(),
                building.locationSource(),
                building.latitude() == null ? null : building.latitude().doubleValue(),
                building.longitude() == null ? null : building.longitude().doubleValue(),
                building.parentBuildingId());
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

    private static ComponentItem item(RecognizedComponent c) {
        return new ComponentItem(c.type().name(), c.label(), c.value(), c.text(), c.raw(), c.rawStart(), c.rawEnd(),
                c.source().name(),
                c.structureStatus() == null ? null : c.structureStatus().name());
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
}
