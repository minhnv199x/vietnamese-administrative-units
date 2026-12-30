package vn.pmtn.vnadmin.normalization;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import vn.pmtn.vnadmin.normalization.admin.AdminEra;
import vn.pmtn.vnadmin.normalization.admin.AdminNameEntry;
import vn.pmtn.vnadmin.normalization.admin.AdminNameKeys;
import vn.pmtn.vnadmin.normalization.admin.AdminUnitLevel;
import vn.pmtn.vnadmin.normalization.admin.AdministrativeNameIndex;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;

/** Small slice of the Hà Nội / Hồ Chí Minh catalogs, keyed the same way as the production index. */
public class FakeAdministrativeNameIndex implements AdministrativeNameIndex {

    public static final SelectedAdministrativeUnit AN_KHANH = new SelectedAdministrativeUnit(
            "09877", "An Khánh", "Xã An Khánh", "Xã", "01", "Hà Nội", "Thành phố Hà Nội", "Thành phố", "13000");
    public static final SelectedAdministrativeUnit LANG = new SelectedAdministrativeUnit(
            "00199", "Láng", "Phường Láng", "Phường", "01", "Hà Nội", "Thành phố Hà Nội", "Thành phố", "11500");
    public static final SelectedAdministrativeUnit SAI_GON = new SelectedAdministrativeUnit(
            "26734", "Sài Gòn", "Phường Sài Gòn", "Phường", "79", "Hồ Chí Minh", "Thành phố Hồ Chí Minh",
            "Thành phố", "70000");
    public static final SelectedAdministrativeUnit TAY_HO = new SelectedAdministrativeUnit(
            "00091", "Tây Hồ", "Phường Tây Hồ", "Phường", "01", "Hà Nội", "Thành phố Hà Nội", "Thành phố", "12500");
    public static final SelectedAdministrativeUnit THANH_XUAN = new SelectedAdministrativeUnit(
            "00367", "Thanh Xuân", "Phường Thanh Xuân", "Phường", "01", "Hà Nội", "Thành phố Hà Nội", "Thành phố",
            "11400");
    public static final SelectedAdministrativeUnit THU_DUC = new SelectedAdministrativeUnit(
            "26800", "Thủ Đức", "Phường Thủ Đức", "Phường", "79", "Hồ Chí Minh", "Thành phố Hồ Chí Minh",
            "Thành phố", "71300");

    public static final SelectedAdministrativeUnit HOAN_KIEM = new SelectedAdministrativeUnit(
            "00070", "Hoàn Kiếm", "Phường Hoàn Kiếm", "Phường", "01", "Hà Nội", "Thành phố Hà Nội", "Thành phố",
            "11000");
    public static final SelectedAdministrativeUnit BA_DINH = new SelectedAdministrativeUnit(
            "00004", "Ba Đình", "Phường Ba Đình", "Phường", "01", "Hà Nội", "Thành phố Hà Nội", "Thành phố",
            "11100");
    public static final SelectedAdministrativeUnit TAN_SON_HOA = new SelectedAdministrativeUnit(
            "25960", "Tân Sơn Hòa", "Phường Tân Sơn Hòa", "Phường", "79", "Hồ Chí Minh", "Thành phố Hồ Chí Minh",
            "Thành phố", "72100");
    public static final SelectedAdministrativeUnit HAC_THANH = new SelectedAdministrativeUnit(
            "14797", "Hạc Thành", "Phường Hạc Thành", "Phường", "38", "Thanh Hóa", "Tỉnh Thanh Hóa", "Tỉnh", "40000");
    public static final SelectedAdministrativeUnit DAI_THANH = new SelectedAdministrativeUnit(
            "00664", "Đại Thanh", "Xã Đại Thanh", "Xã", "01", "Hà Nội", "Thành phố Hà Nội", "Thành phố", "10000");
    public static final SelectedAdministrativeUnit VAN_MIEU = new SelectedAdministrativeUnit(
            "00226", "Văn Miếu - Quốc Tử Giám", "Phường Văn Miếu - Quốc Tử Giám", "Phường", "01", "Hà Nội",
            "Thành phố Hà Nội", "Thành phố", "11500");
    public static final SelectedAdministrativeUnit XUAN_HUONG = new SelectedAdministrativeUnit(
            "24781", "Xuân Hương - Đà Lạt", "Phường Xuân Hương - Đà Lạt", "Phường", "68", "Lâm Đồng",
            "Tỉnh Lâm Đồng", "Tỉnh", "67000");
    public static final SelectedAdministrativeUnit BACH_MAI = new SelectedAdministrativeUnit(
            "00292", "Bạch Mai", "Phường Bạch Mai", "Phường", "01", "Hà Nội", "Thành phố Hà Nội", "Thành phố",
            "11600");
    public static final SelectedAdministrativeUnit TU_LIEM = new SelectedAdministrativeUnit(
            "00592", "Từ Liêm", "Phường Từ Liêm", "Phường", "01", "Hà Nội", "Thành phố Hà Nội", "Thành phố",
            "12000");

    public static final Map<String, SelectedAdministrativeUnit> SELECTED = Map.ofEntries(
            Map.entry("AN_KHANH", AN_KHANH), Map.entry("LANG", LANG), Map.entry("SAI_GON", SAI_GON),
            Map.entry("TAY_HO", TAY_HO), Map.entry("THANH_XUAN", THANH_XUAN), Map.entry("THU_DUC", THU_DUC),
            Map.entry("HOAN_KIEM", HOAN_KIEM), Map.entry("BA_DINH", BA_DINH), Map.entry("TAN_SON_HOA", TAN_SON_HOA),
            Map.entry("HAC_THANH", HAC_THANH), Map.entry("DAI_THANH", DAI_THANH), Map.entry("VAN_MIEU", VAN_MIEU),
            Map.entry("XUAN_HUONG", XUAN_HUONG), Map.entry("BACH_MAI", BACH_MAI), Map.entry("TU_LIEM", TU_LIEM));

    private final Map<String, List<AdminNameEntry>> entries = new HashMap<>();

    public FakeAdministrativeNameIndex() {
        current(AdminUnitLevel.PROVINCE, "01", "01", "Thành phố Hà Nội", "Hà Nội");
        current(AdminUnitLevel.PROVINCE, "79", "79", "Thành phố Hồ Chí Minh", "Hồ Chí Minh");
        current(AdminUnitLevel.PROVINCE, "48", "48", "Thành phố Đà Nẵng", "Đà Nẵng");
        current(AdminUnitLevel.WARD, "09877", "01", "Xã An Khánh", "An Khánh");
        current(AdminUnitLevel.WARD, "00199", "01", "Phường Láng", "Láng");
        current(AdminUnitLevel.WARD, "00004", "01", "Phường Ba Đình", "Ba Đình");
        current(AdminUnitLevel.WARD, "26734", "79", "Phường Sài Gòn", "Sài Gòn");
        current(AdminUnitLevel.WARD, "26740", "79", "Phường Bến Thành", "Bến Thành");
        current(AdminUnitLevel.WARD, "00091", "01", "Phường Tây Hồ", "Tây Hồ");
        current(AdminUnitLevel.WARD, "00367", "01", "Phường Thanh Xuân", "Thanh Xuân");
        current(AdminUnitLevel.WARD, "00292", "01", "Phường Bạch Mai", "Bạch Mai");
        current(AdminUnitLevel.WARD, "00592", "01", "Phường Từ Liêm", "Từ Liêm");
        current(AdminUnitLevel.WARD, "00622", "01", "Phường Cầu Giấy", "Cầu Giấy");
        current(AdminUnitLevel.WARD, "26800", "79", "Phường Thủ Đức", "Thủ Đức");

        legacy(AdminUnitLevel.PROVINCE, "01", "01", "Thành phố Hà Nội", "Hà Nội");
        legacy(AdminUnitLevel.PROVINCE, "79", "79", "Thành phố Hồ Chí Minh", "Hồ Chí Minh");
        legacy(AdminUnitLevel.PROVINCE, "74", "74", "Tỉnh Bình Dương", "Bình Dương");
        legacy(AdminUnitLevel.PROVINCE, "26", "26", "Tỉnh Vĩnh Phúc", "Vĩnh Phúc");
        legacy(AdminUnitLevel.WARD, "00025", "01", "Phường Vĩnh Phúc", "Vĩnh Phúc");
        legacy(AdminUnitLevel.DISTRICT, "006", "01", "Quận Đống Đa", "Đống Đa");
        legacy(AdminUnitLevel.DISTRICT, "001", "01", "Quận Ba Đình", "Ba Đình");
        legacy(AdminUnitLevel.DISTRICT, "274", "01", "Huyện Hoài Đức", "Hoài Đức");
        legacy(AdminUnitLevel.DISTRICT, "003", "01", "Quận Tây Hồ", "Tây Hồ");
        legacy(AdminUnitLevel.DISTRICT, "009", "01", "Quận Thanh Xuân", "Thanh Xuân");
        legacy(AdminUnitLevel.DISTRICT, "769", "79", "Thành phố Thủ Đức", "Thủ Đức");
        legacy(AdminUnitLevel.DISTRICT, "760", "79", "Quận 1", "Quận 1");
        legacy(AdminUnitLevel.DISTRICT, "771", "79", "Quận 10", "Quận 10");
        legacy(AdminUnitLevel.WARD, "00235", "01", "Phường Láng Hạ", "Láng Hạ");
        legacy(AdminUnitLevel.WARD, "00031", "01", "Phường Thành Công", "Thành Công");
        legacy(AdminUnitLevel.WARD, "00229", "01", "Phường Đồng Nhân", "Đồng Nhân");
        legacy(AdminUnitLevel.WARD, "09877", "01", "Xã An Khánh", "An Khánh");
        legacy(AdminUnitLevel.WARD, "10606", "30", "Xã Đa Sỹ", "Đa Sỹ");
        legacy(AdminUnitLevel.WARD, "10570", "30", "Phường Tân Hưng", "Tân Hưng");
        legacy(AdminUnitLevel.WARD, "26740", "79", "Phường Bến Nghé", "Bến Nghé");
        legacy(AdminUnitLevel.WARD, "27199", "79", "Phường 15", "Phường 15");

        current(AdminUnitLevel.WARD, "00070", "01", "Phường Hoàn Kiếm", "Hoàn Kiếm");
        current(AdminUnitLevel.WARD, "25960", "79", "Phường Tân Sơn Hòa", "Tân Sơn Hòa");
        current(AdminUnitLevel.WARD, "14797", "38", "Phường Hạc Thành", "Hạc Thành");
        current(AdminUnitLevel.PROVINCE, "38", "38", "Tỉnh Thanh Hóa", "Thanh Hóa");
        legacy(AdminUnitLevel.PROVINCE, "38", "38", "Tỉnh Thanh Hóa", "Thanh Hóa");
        current(AdminUnitLevel.PROVINCE, "62", "62", "Tỉnh Kon Tum", "Kon Tum");
        legacy(AdminUnitLevel.PROVINCE, "62", "62", "Tỉnh Kon Tum", "Kon Tum");
        legacy(AdminUnitLevel.WARD, "09556", "01", "Phường Kiến Hưng", "Kiến Hưng");
        legacy(AdminUnitLevel.WARD, "00166", "01", "Phường Quan Hoa", "Quan Hoa");
        legacy(AdminUnitLevel.WARD, "00170", "01", "Phường Trần Hưng Đạo", "Trần Hưng Đạo");
        legacy(AdminUnitLevel.DISTRICT, "002", "01", "Quận Hoàn Kiếm", "Hoàn Kiếm");
        legacy(AdminUnitLevel.DISTRICT, "008", "01", "Quận Hoàng Mai", "Hoàng Mai");
        legacy(AdminUnitLevel.DISTRICT, "268", "01", "Quận Hà Đông", "Hà Đông");
        legacy(AdminUnitLevel.DISTRICT, "005", "01", "Quận Cầu Giấy", "Cầu Giấy");
        legacy(AdminUnitLevel.DISTRICT, "007", "01", "Quận Long Biên", "Long Biên");
        legacy(AdminUnitLevel.DISTRICT, "019", "01", "Quận Nam Từ Liêm", "Nam Từ Liêm");
        legacy(AdminUnitLevel.DISTRICT, "027", "01", "Huyện Thanh Oai", "Thanh Oai");
        legacy(AdminUnitLevel.WARD, "00634", "01", "Phường Đại Mỗ", "Đại Mỗ");
        legacy(AdminUnitLevel.WARD, "00454", "01", "Xã Cổ Loa", "Cổ Loa");
        legacy(AdminUnitLevel.WARD, "00145", "01", "Phường Bồ Đề", "Bồ Đề");
        legacy(AdminUnitLevel.DISTRICT, "074", "01", "Huyện Lạng Giang", "Lạng Giang");
        legacy(AdminUnitLevel.DISTRICT, "282", "01", "Huyện Phúc Thọ", "Phúc Thọ");
        legacy(AdminUnitLevel.DISTRICT, "766", "79", "Quận Tân Bình", "Tân Bình");
        legacy(AdminUnitLevel.DISTRICT, "385", "38", "Huyện Quan Hóa", "Quan Hóa");
        legacy(AdminUnitLevel.WARD, "00037", "01", "Phường Lý Thái Tổ", "Lý Thái Tổ");
        legacy(AdminUnitLevel.WARD, "00226", "01", "Phường Khâm Thiên", "Khâm Thiên");
        legacy(AdminUnitLevel.WARD, "00271", "01", "Phường Phố Huế", "Phố Huế");
        legacy(AdminUnitLevel.WARD, "00103", "01", "Phường Liễu Giai", "Liễu Giai");
        legacy(AdminUnitLevel.WARD, "09550", "01", "Phường Văn Quán", "Văn Quán");
        current(AdminUnitLevel.WARD, "00664", "01", "Xã Đại Thanh", "Đại Thanh");
        current(AdminUnitLevel.WARD, "00226", "01", "Phường Văn Miếu - Quốc Tử Giám", "Văn Miếu - Quốc Tử Giám");
        current(AdminUnitLevel.WARD, "08611", "25", "Xã Văn Miếu", "Văn Miếu");
        current(AdminUnitLevel.PROVINCE, "25", "25", "Tỉnh Phú Thọ", "Phú Thọ");
        current(AdminUnitLevel.WARD, "24781", "68", "Phường Xuân Hương - Đà Lạt", "Xuân Hương - Đà Lạt");
        current(AdminUnitLevel.PROVINCE, "68", "68", "Tỉnh Lâm Đồng", "Lâm Đồng");
        legacy(AdminUnitLevel.PROVINCE, "68", "68", "Tỉnh Lâm Đồng", "Lâm Đồng");
        legacy(AdminUnitLevel.WARD, "00640", "01", "Xã Đại Thanh", "Đại Thanh");
        legacy(AdminUnitLevel.WARD, "00064", "01", "Phường Hồng Hà", "Hồng Hà");
        legacy(AdminUnitLevel.WARD, "00655", "01", "Xã Tứ Hiệp", "Tứ Hiệp");
        legacy(AdminUnitLevel.WARD, "26992", "79", "Phường 2", "Phường 2");
        legacy(AdminUnitLevel.WARD, "14800", "38", "Phường Lam Sơn", "Lam Sơn");
    }

    // Hải Dương (30) merged into area touching Bắc Ninh/Hải Phòng selections in samples — map via 01/79 for tests
    // by also listing 30 under Hà Nội legacy set when needed.

    @Override
    public List<AdminNameEntry> find(String lookupKey) {
        return entries.getOrDefault(lookupKey, List.of());
    }

    @Override
    public Set<String> legacyProvinceCodesOf(String currentProvinceCode) {
        return switch (currentProvinceCode) {
            case "01" -> Set.of("01", "30");
            case "79" -> Set.of("79", "74", "77");
            default -> Set.of(currentProvinceCode);
        };
    }

    private void current(AdminUnitLevel level, String code, String provinceCode, String fullName, String shortName) {
        add(new AdminNameEntry(level, AdminEra.CURRENT, code, provinceCode, fullName), fullName, shortName);
    }

    private void legacy(AdminUnitLevel level, String code, String provinceCode, String fullName, String shortName) {
        add(new AdminNameEntry(level, AdminEra.LEGACY, code, provinceCode, fullName), fullName, shortName);
    }

    private void add(AdminNameEntry entry, String fullName, String shortName) {
        for (String key : AdminNameKeys.catalogKeys(fullName, shortName)) {
            entries.computeIfAbsent(key, k -> new ArrayList<>()).add(entry);
        }
    }
}
