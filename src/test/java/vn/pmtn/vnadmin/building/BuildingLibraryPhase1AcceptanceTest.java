package vn.pmtn.vnadmin.building;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.building.entity.Building;
import vn.pmtn.vnadmin.building.entity.BuildingAlias;
import vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex;
import vn.pmtn.vnadmin.normalization.NormalizationResult;
import vn.pmtn.vnadmin.normalization.NormalizationStatus;
import vn.pmtn.vnadmin.normalization.RecognizedComponent;
import vn.pmtn.vnadmin.normalization.VadsAddressNormalizer;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;

/**
 * Acceptance suite for {@code development/building-library-phase1-match-create-spec.md} groups A–I.
 * Ward under test: An Khánh ({@code 09877}).
 */
class BuildingLibraryPhase1AcceptanceTest {

    private static final SelectedAdministrativeUnit AN_KHANH = FakeAdministrativeNameIndex.AN_KHANH;
    private static final String OTHER_WARD = "00199";

    private InMemoryBuildingLibraryStore store;
    private BuildingLibraryService library;
    private VadsAddressNormalizer normalizer;

    @BeforeEach
    void setUp() {
        store = new InMemoryBuildingLibraryStore();
        library = new BuildingLibraryService(store);
        VadsRules rules = VadsRuleLoader.loadDefault();
        normalizer = new VadsAddressNormalizer(rules, new FakeAdministrativeNameIndex());
    }

    private NormalizationResult normalize(String detail, String full) {
        return normalizer.normalize(detail, full, AN_KHANH);
    }

    private BuildingAttachment attach(NormalizationResult r) {
        Map<RecognizedComponent, BuildingAttachment> map = library.resolveAfterNormalize(r);
        assertThat(map).isNotEmpty();
        return r.components().stream()
                .filter(c -> c.type() == ComponentType.BUILDING || c.type() == ComponentType.TOWER)
                .map(map::get)
                .filter(a -> a != null)
                .reduce((a, b) -> b)
                .orElseGet(() -> map.values().iterator().next());
    }

    private long buildingsWithKey(String matchKey) {
        return store.buildings().values().stream()
                .filter(b -> matchKey.equals(b.getMatchKey()))
                .count();
    }

    @Nested
    @DisplayName("A — Nhiều cách gọi, một toà")
    class GroupA {

        @Test
        @DisplayName("A1 Toà Gemek 2 rồi Chung cư Gemek 2 → hai mã theo loại")
        void a1_toaThenChungCuDifferentIds() {
            NormalizationResult toa = normalize(
                    "Toà Gemek 2, Khu đô thị Nam An Khánh",
                    "Toà Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội");
            BuildingAttachment a1 = attach(toa);

            NormalizationResult cc = normalize(
                    "Chung cư Gemek 2, Khu đô thị Nam An Khánh",
                    "Chung cư Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội");
            BuildingAttachment a2 = attach(cc);

            assertThat(a2.buildingId()).isNotEqualTo(a1.buildingId());
            assertThat(attach(cc).buildingId()).isEqualTo(a2.buildingId());
            assertThat(attach(toa).buildingId()).isEqualTo(a1.buildingId());
            assertThat(buildingsWithKey("gemek2")).isEqualTo(2);
            assertThat(store.aliases()).hasSizeGreaterThanOrEqualTo(2);
            assertThat(store.aliases().values())
                    .extracting(BuildingAlias::getAliasRaw)
                    .anyMatch(raw -> raw.contains("Toà"))
                    .anyMatch(raw -> raw.contains("Chung cư"));
        }

        @Test
        @DisplayName("A2 Toà GEMEK2 rồi Toà Gemek 2 → cùng mã")
        void a2_gluedThenSpaced() {
            NormalizationResult glued = normalize(
                    "Căn hộ 2515A, Toà GEMEK2",
                    "Căn hộ 2515A, Toà GEMEK2, Xã An Khánh, Thành phố Hà Nội");
            BuildingAttachment a1 = attach(glued);

            NormalizationResult spaced = normalize(
                    "Căn hộ 2515A, Toà Gemek 2",
                    "Căn hộ 2515A, Toà Gemek 2, Xã An Khánh, Thành phố Hà Nội");
            BuildingAttachment a2 = attach(spaced);

            assertThat(BuildingLibraryService.buildingMatchKey("GEMEK2")).isEqualTo("gemek2");
            assertThat(a2.buildingId()).isEqualTo(a1.buildingId());
            assertThat(store.buildings()).hasSize(1);
        }

        @Test
        @DisplayName("A3 Toà Gemek 2 rồi Toà Gemek TOWER2 → cùng mã; match_key gemek2")
        void a3_towerNoiseCollapsed() {
            assertThat(BuildingLibraryService.buildingMatchKey("Gemek TOWER2")).isEqualTo("gemek2");

            NormalizationResult a = normalize(
                    "Toà Gemek 2",
                    "Toà Gemek 2, Xã An Khánh, Thành phố Hà Nội");
            Integer id = attach(a).buildingId();

            NormalizationResult b = normalize(
                    "Toà Gemek TOWER2",
                    "Toà Gemek TOWER2, Xã An Khánh, Thành phố Hà Nội");
            assertThat(attach(b).buildingId()).isEqualTo(id);
            assertThat(store.buildings()).hasSize(1);
            assertThat(store.buildings().values().iterator().next().getMatchKey()).isEqualTo("gemek2");
        }

        @Test
        @DisplayName("A4 VERIFIED gemek2 sẵn → gắn đúng, không tạo thêm")
        void a4_matchExistingVerified() {
            Building seeded = store.seedVerified(
                    "Gemek 2", "tower", "gemek2",
                    AN_KHANH.wardCode(), AN_KHANH.provinceCode(),
                    "GEMEK 2");

            NormalizationResult r = normalize(
                    "căn 100, toà gemek 2, kđt nam an khánh",
                    "căn 100, toà gemek 2, kđt nam an khánh, Xã An Khánh, Thành phố Hà Nội");
            BuildingAttachment att = attach(r);

            assertThat(att.buildingId()).isEqualTo(seeded.getId());
            assertThat(buildingsWithKey("gemek2")).isEqualTo(1);
            assertThat(store.aliases()).hasSizeGreaterThanOrEqualTo(2);
        }
    }

    @Nested
    @DisplayName("B — Phân biệt Toà / Chung cư")
    class GroupB {

        @Test
        @DisplayName("B1 cùng match_key gemek2 vẫn giữ đúng loại")
        void b1_keepDistinctTypes() {
            attach(normalize(
                    "Toà Gemek 2, Khu đô thị Nam An Khánh",
                    "Toà Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội"));
            attach(normalize(
                    "Chung cư Gemek 2, Khu đô thị Nam An Khánh",
                    "Chung cư Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội"));

            long gemek2 = store.buildings().values().stream()
                    .filter(b -> "gemek2".equals(b.getMatchKey()))
                    .count();
            assertThat(gemek2).isEqualTo(2);
            assertThat(store.buildings().values()).filteredOn(b -> "gemek2".equals(b.getMatchKey()))
                    .extracting(b -> b.getBuildingType()).containsExactlyInAnyOrder("BUILDING", "COMPLEX");
        }
    }

    @Nested
    @DisplayName("C — Hai phường cùng tên toà")
    class GroupC {

        @Test
        @DisplayName("C1 CT1 phường khác không nhầm với An Khánh")
        void c1_wardScoped() {
            store.seedVerified("CT1", "tower", "ct1", OTHER_WARD, "01", "Toà CT1");
            store.seedVerifiedWithLocation(
                    "CT1", "tower", "ct1",
                    AN_KHANH.wardCode(), AN_KHANH.provinceCode(),
                    "Toà CT1",
                    new BigDecimal("21.0100000"), new BigDecimal("105.8100000"));

            NormalizationResult r = normalize(
                    "Toà CT1, Khu đô thị Green",
                    "Toà CT1, Khu đô thị Green, Xã An Khánh, Thành phố Hà Nội");
            BuildingAttachment att = attach(r);

            assertThat(att.latitude()).isEqualByComparingTo("21.0100000");
            assertThat(buildingsWithKey("ct1")).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("D — Tạo mới và gọi lại")
    class GroupD {

        @Test
        @DisplayName("D1 Toà CT9 gọi 2 lần → cùng mã; 1 PENDING; alias usage tăng")
        void d1_idempotentCreate() {
            NormalizationResult first = normalize(
                    "Toà CT9, Khu đô thị Green",
                    "Toà CT9, Khu đô thị Green, Xã An Khánh, Thành phố Hà Nội");
            BuildingAttachment a1 = attach(first);

            NormalizationResult second = normalize(
                    "Toà CT9, Khu đô thị Green",
                    "Toà CT9, Khu đô thị Green, Xã An Khánh, Thành phố Hà Nội");
            BuildingAttachment a2 = attach(second);

            assertThat(a2.buildingId()).isEqualTo(a1.buildingId());
            assertThat(buildingsWithKey("ct9")).isEqualTo(1);
            Building building = store.buildings().values().stream()
                    .filter(b -> "ct9".equals(b.getMatchKey()))
                    .findFirst()
                    .orElseThrow();
            assertThat(building.getBuildingStatus()).isEqualTo("PENDING");
            assertThat(building.getUsageCount()).isGreaterThanOrEqualTo(2);
            assertThat(store.aliases().values().stream()
                    .filter(a -> a.getBuildingId().equals(building.getId()))
                    .findFirst()
                    .orElseThrow()
                    .getUsageCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("D2 chuẩn hóa thất bại / không có toà → không ghi thư viện")
        void d2_unresolvedOrNoBuildingNoWrite() {
            NormalizationResult r = normalize(
                    "PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA)",
                    "PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA), Xã An Khánh, Thành phố Hà Nội");
            library.resolveAfterNormalize(r);
            assertThat(store.buildings()).isEmpty();
            assertThat(store.aliases()).isEmpty();
        }
    }

    @Nested
    @DisplayName("E — Không tạo rác")
    class GroupE {
        @Test
        void addressLikeComplexRetainsTypeWithoutIdentity() {
            String raw = "Chung cư Số 10 Hoa Lư";
            var result = normalize(raw, raw + ", Xã An Khánh, Thành phố Hà Nội");
            var address = new vn.pmtn.vnadmin.normalization.RecognizedComponent(
                    vn.pmtn.vnadmin.normalization.rules.ComponentType.BUILDING, "Chung cư", "Số 10 Hoa Lư",
                    raw, raw, "Số 10 Hoa Lư", 0, raw.length(), null, 0, null);
            assertThat(BuildingLibraryService.componentTypeOf(address, null)).isEqualTo("COMPLEX");
            assertThat(library.resolveAfterNormalize(result)).isEmpty();
        }

        @Test
        void numericTowerOnlyWithinComplex() {
            for (String raw : java.util.List.of("Toà 3", "Toà 3, Chung cư Gemek", "Toà 3, Chung cư Gemek",
                    "Toà 3, Chung cư Home City")) {
                library.resolveAfterNormalize(normalize(raw, raw + ", Xã An Khánh, Thành phố Hà Nội"));
            }
            assertThat(store.buildings().values()).filteredOn(b -> "3".equals(b.getName()))
                    .extracting(b -> b.getParentBuildingId()).hasSize(2).doesNotContainNull().doesNotHaveDuplicates();
        }


        @Test
        @DisplayName("E1 match_key chỉ còn số → không tạo")
        void e1_digitOnlyRejected() {
            assertThat(BuildingLibraryService.buildingMatchKey("2")).isEqualTo("2");
            assertThat(BuildingLibraryService.isUsableMatchKey("2")).isFalse();
            assertThat(BuildingLibraryService.isUsableMatchKey("a2")).isTrue();
            assertThat(BuildingLibraryService.isUsableMatchKey("ct1")).isTrue();
        }

        @Test
        @DisplayName("E2 Gemek (không số 2) không bắt buộc gộp với Gemek 2")
        void e2_gemekWithoutDigitSeparate() {
            attach(normalize(
                    "Toà Gemek 2",
                    "Toà Gemek 2, Xã An Khánh, Thành phố Hà Nội"));
            attach(normalize(
                    "Toà Gemek",
                    "Toà Gemek, Xã An Khánh, Thành phố Hà Nội"));

            assertThat(store.buildings().values())
                    .extracting(Building::getMatchKey)
                    .contains("gemek2", "gemek");
            assertThat(store.buildings()).hasSize(2);
        }

        @Test
        @DisplayName("E3 Toà CT1 được tạo / tìm bình thường")
        void e3_ct1Ok() {
            BuildingAttachment a = attach(normalize(
                    "Toà CT1, Khu đô thị Green",
                    "Toà CT1, Khu đô thị Green, Xã An Khánh, Thành phố Hà Nội"));
            assertThat(a.buildingId()).isNotNull();
            assertThat(buildingsWithKey("ct1")).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("F — Mơ hồ")
    class GroupF {

        @Test
        @DisplayName("F1 hai VERIFIED cùng match_key → không gắn, không tạo")
        void f1_twoVerifiedAmbiguous() {
            store.seedVerified("CT1", "tower", "ct1", AN_KHANH.wardCode(), AN_KHANH.provinceCode(), "Toà CT1 A");
            store.seedVerified("CT1", "tower", "ct1", AN_KHANH.wardCode(), AN_KHANH.provinceCode(), "Toà CT1 B");

            NormalizationResult r = normalize(
                    "Toà CT1, Khu đô thị Green",
                    "Toà CT1, Khu đô thị Green, Xã An Khánh, Thành phố Hà Nội");
            Map<RecognizedComponent, BuildingAttachment> map = library.resolveAfterNormalize(r);

            RecognizedComponent building = r.components().stream()
                    .filter(c -> c.type() == ComponentType.BUILDING || c.type() == ComponentType.TOWER)
                    .findFirst()
                    .orElse(null);
            if (building != null) {
                assertThat(map.get(building)).isNull();
            }
            assertThat(buildingsWithKey("ct1")).isEqualTo(2);
        }

        @Test
        @DisplayName("F2 hai PENDING cùng match_key → lấy bản cũ hơn; không tạo thêm")
        void f2_twoPendingPickOldest() {
            Building older = store.seedPending(
                    "CT9", "tower", "ct9",
                    AN_KHANH.wardCode(), AN_KHANH.provinceCode(), "Toà CT9 #old");
            store.seedPending(
                    "CT9", "tower", "ct9",
                    AN_KHANH.wardCode(), AN_KHANH.provinceCode(), "Toà CT9 #new");

            NormalizationResult r = normalize(
                    "Toà CT9, Khu đô thị Green",
                    "Toà CT9, Khu đô thị Green, Xã An Khánh, Thành phố Hà Nội");
            BuildingAttachment att = attach(r);

            assertThat(att.buildingId()).isEqualTo(older.getId());
            assertThat(buildingsWithKey("ct9")).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("G — Bỏ sảnh")
    class GroupG {

        @Test
        @DisplayName("G1 Sảnh A không tạo toà kiểu sảnh")
        void g1_lobbySkipped() {
            NormalizationResult r = normalize(
                    "P1409 SẢNH A CC THE ZEI",
                    "P1409 SẢNH A CC THE ZEI, Xã An Khánh, Thành phố Hà Nội");
            assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
            library.resolveAfterNormalize(r);

            long sanhCount = store.buildings().values().stream()
                    .filter(b -> "building_access".equals(b.getMatchRole()))
                    .count();
            assertThat(sanhCount).isZero();
        }
    }

    @Nested
    @DisplayName("H — Không làm hỏng chuẩn hóa")
    class GroupH {

        @Test
        @DisplayName("H1 status + câu chuẩn không đổi; thư viện chỉ gắn mã")
        void h1_normalizeUnchanged() {
            NormalizationResult r = normalize(
                    "Toà Gemek 2, Khu đô thị Nam An Khánh",
                    "Toà Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội");
            assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
            String detailBefore = r.normalizedDetailAddress();
            String addressBefore = r.normalizedAddress();
            NormalizationStatus statusBefore = r.status();

            BuildingAttachment att = attach(r);

            assertThat(r.status()).isEqualTo(statusBefore);
            assertThat(r.normalizedDetailAddress()).isEqualTo(detailBefore);
            assertThat(r.normalizedAddress()).isEqualTo(addressBefore);
            assertThat(att.buildingId()).isNotNull();
        }
    }

    @Nested
    @DisplayName("I — Tọa độ")
    class GroupI {

        @Test
        @DisplayName("I1 VERIFIED + location VERIFIED → có lat/lng")
        void i1_coordsWhenLocationVerified() {
            store.seedVerifiedWithLocation(
                    "Gemek 2", "tower", "gemek2",
                    AN_KHANH.wardCode(), AN_KHANH.provinceCode(),
                    "Toà Gemek 2",
                    new BigDecimal("21.0150000"), new BigDecimal("105.8150000"));

            BuildingAttachment att = attach(normalize(
                    "p2515a gemek 2 kđt nam an khánh",
                    "p2515a gemek 2 kđt nam an khánh, Xã An Khánh, Thành phố Hà Nội"));

            assertThat(att.buildingStatus()).isEqualTo("VERIFIED");
            assertThat(att.locationStatus()).isEqualTo("VERIFIED");
            assertThat(att.latitude()).isEqualByComparingTo("21.0150000");
            assertThat(att.longitude()).isEqualByComparingTo("105.8150000");
        }

        @Test
        @DisplayName("I2 VERIFIED nhưng chưa vị trí → có mã, không lat/lng")
        void i2_verifiedNoLocation() {
            store.seedVerified(
                    "Gemek 2", "tower", "gemek2",
                    AN_KHANH.wardCode(), AN_KHANH.provinceCode(),
                    "Toà Gemek 2");

            BuildingAttachment att = attach(normalize(
                    "Toà Gemek 2",
                    "Toà Gemek 2, Xã An Khánh, Thành phố Hà Nội"));

            assertThat(att.buildingId()).isNotNull();
            assertThat(att.buildingStatus()).isEqualTo("VERIFIED");
            assertThat(att.latitude()).isNull();
            assertThat(att.longitude()).isNull();
        }

        @Test
        @DisplayName("I3 PENDING mới → không lat/lng")
        void i3_pendingNoCoords() {
            BuildingAttachment att = attach(normalize(
                    "Toà CT9, Khu đô thị Green",
                    "Toà CT9, Khu đô thị Green, Xã An Khánh, Thành phố Hà Nội"));

            assertThat(att.buildingStatus()).isEqualTo("PENDING");
            assertThat(att.locationStatus()).isEqualTo("EMPTY");
            assertThat(att.latitude()).isNull();
            assertThat(att.longitude()).isNull();
        }
    }
}
