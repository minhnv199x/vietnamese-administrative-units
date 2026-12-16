package vn.pmtn.vnadmin.normalization.service;

import org.springframework.stereotype.Component;
import vn.pmtn.vnadmin.catalog.entity.AdministrativeUnit;
import vn.pmtn.vnadmin.catalog.entity.Province;
import vn.pmtn.vnadmin.catalog.entity.Ward;
import vn.pmtn.vnadmin.catalog.repo.AdministrativeUnitRepository;
import vn.pmtn.vnadmin.catalog.repo.ProvinceRepository;
import vn.pmtn.vnadmin.catalog.repo.WardRepository;
import vn.pmtn.vnadmin.config.CodeNormalizer;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;

/** Loads the ward chosen in the dropdown and its province from the current catalog. */
@Component
public class SelectedAdministrativeUnitResolver {

    private final WardRepository wardRepository;
    private final ProvinceRepository provinceRepository;
    private final AdministrativeUnitRepository administrativeUnitRepository;

    public SelectedAdministrativeUnitResolver(WardRepository wardRepository,
                                              ProvinceRepository provinceRepository,
                                              AdministrativeUnitRepository administrativeUnitRepository) {
        this.wardRepository = wardRepository;
        this.provinceRepository = provinceRepository;
        this.administrativeUnitRepository = administrativeUnitRepository;
    }

    public SelectedAdministrativeUnit resolve(String wardCode) {
        String code = CodeNormalizer.ward(wardCode);
        if (code == null) throw new InvalidWardCodeException(wardCode);
        Ward ward = wardRepository.findById(code).orElseThrow(() -> new InvalidWardCodeException(wardCode));
        Province province = ward.getProvinceCode() == null ? null
                : provinceRepository.findById(ward.getProvinceCode()).orElse(null);
        if (province == null) throw new InvalidWardCodeException(wardCode);
        return new SelectedAdministrativeUnit(
                ward.getCode(), ward.getName(), ward.getFullName(), prefix(ward.getAdministrativeUnitId()),
                province.getCode(), province.getName(), province.getFullName(),
                prefix(province.getAdministrativeUnitId()),
                ward.getPostalCode());
    }

    private String prefix(Integer unitId) {
        if (unitId == null) return null;
        return administrativeUnitRepository.findById(unitId).map(AdministrativeUnit::getShortName).orElse(null);
    }
}
