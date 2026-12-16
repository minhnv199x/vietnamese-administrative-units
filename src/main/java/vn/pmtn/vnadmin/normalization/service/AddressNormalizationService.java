package vn.pmtn.vnadmin.normalization.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeRequest;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.AdminUnitItem;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.AdministrativeInfo;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.ComponentItem;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.MentionItem;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.SourceMetadata;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.UnresolvedItem;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.WarningItem;
import vn.pmtn.vnadmin.normalization.NormalizationResult;
import vn.pmtn.vnadmin.normalization.RecognizedComponent;
import vn.pmtn.vnadmin.normalization.VadsAddressNormalizer;
import vn.pmtn.vnadmin.normalization.admin.AdminMention;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;

@Service
public class AddressNormalizationService {

    static final String ENGINE = "vads-rule-based";
    static final String ADMIN_SOURCE = "WARD_CODE";
    static final String ADMIN_REFERENCE = "catalog:wards,provinces,legacy_units,ward_mappings";

    private final SelectedAdministrativeUnitResolver resolver;
    private final VadsAddressNormalizer normalizer;
    private final VadsRules rules;

    public AddressNormalizationService(SelectedAdministrativeUnitResolver resolver, VadsAddressNormalizer normalizer,
                                       VadsRules rules) {
        this.resolver = resolver;
        this.normalizer = normalizer;
        this.rules = rules;
    }

    public AddressNormalizeResponse normalize(AddressNormalizeRequest request) {
        SelectedAdministrativeUnit selected = resolver.resolve(request.wardCode());
        return toResponse(normalizer.normalize(request.detailAddress(), request.fullAddress(), selected));
    }

    AddressNormalizeResponse toResponse(NormalizationResult r) {
        List<ComponentItem> componentList = r.components().stream().map(AddressNormalizationService::item).toList();

        Map<String, Object> components = new LinkedHashMap<>();
        for (int i = 0; i < r.components().size(); i++) {
            RecognizedComponent c = r.components().get(i);
            components.putIfAbsent(c.type().jsonKey(), componentList.get(i));
            if (c.type() == ComponentType.HOUSE_NUMBER) components.putIfAbsent("houseNumberRaw", c.rawValue());
        }
        SelectedAdministrativeUnit sel = r.selected();
        components.put("ward", new AdminUnitItem(sel.wardCode(), sel.wardName(), sel.wardFullName(), sel.wardPrefix()));
        components.put("province", new AdminUnitItem(sel.provinceCode(), sel.provinceName(), sel.provinceFullName(),
                sel.provincePrefix()));
        components.put("postalCode", sel.postalCode());
        components.put("country", rules.country());

        return new AddressNormalizeResponse(
                rules.standard(),
                rules.standardVersion(),
                r.rawDetailAddress(),
                r.rawFullAddress(),
                r.normalizedDetailAddress(),
                r.normalizedAddress(),
                r.status().name(),
                components,
                componentList,
                new AdministrativeInfo(ADMIN_SOURCE, r.conversionStatus(), r.legacyAddress(),
                        r.mentions().stream().map(AddressNormalizationService::mention).toList()),
                r.warnings().stream()
                        .map(w -> new WarningItem(w.code().name(), w.level().name(), w.field(), w.text(), w.message()))
                        .toList(),
                r.unresolved().stream()
                        .map(u -> new UnresolvedItem(u.text(), u.rawStart(), u.rawEnd(), u.reason().name(),
                                u.candidateTypes().stream().map(Enum::name).toList()))
                        .toList(),
                new SourceMetadata(ENGINE, rules.rulesVersion(), rules.abbreviationsVersion(), ADMIN_REFERENCE));
    }

    private static ComponentItem item(RecognizedComponent c) {
        return new ComponentItem(c.type().name(), c.label(), c.value(), c.text(), c.raw(), c.rawStart(), c.rawEnd(),
                c.source().name(),
                c.structureStatus() == null ? null : c.structureStatus().name());
    }

    private static MentionItem mention(AdminMention m) {
        return new MentionItem(m.field(), m.text(), m.rawStart(), m.rawEnd(),
                m.level() == null ? null : m.level().name(), m.era() == null ? null : m.era().name(),
                m.status().name(), m.matchedCode(), m.matchedName());
    }
}
