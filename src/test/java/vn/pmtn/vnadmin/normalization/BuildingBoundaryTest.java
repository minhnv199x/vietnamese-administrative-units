package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;
import static vn.pmtn.vnadmin.normalization.rules.ComponentType.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

class BuildingBoundaryTest {
    private final VadsAddressNormalizer engine =
            new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());

    private NormalizationResult normalize(String detail) {
        return engine.normalize(detail, detail + ", Phường Láng, Thành phố Hà Nội", LANG);
    }

    private NormalizationResult inWard(String detail, String code) {
        var ward = new vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit(
                code, "Láng", "Phường Láng", "Phường", "01", "Hà Nội", "Thành phố Hà Nội", "Thành phố", "11500");
        return engine.normalize(detail, detail + ", Thành phố Hà Nội", ward);
    }

    @Test
    void exactWardBoundaryKeepsProjectNumberAndSourceSpans() {
        String raw = "Toà Vinaconex 7 136 Hồ Tùng Mậu";
        var result = inWard(raw, "00619");
        assertThat(result.components()).extracting(RecognizedComponent::value)
                .containsExactly("Vinaconex 7", "136", "Hồ Tùng Mậu");
        for (var c : result.components()) assertThat(raw.substring(c.rawStart(), c.rawEnd())).isEqualTo(c.raw());
        assertThat(normalize(raw).components()).noneMatch(c -> c.type() == HOUSE_NUMBER);
        assertThat(inWard(raw.replace("136", "137"), "00619").components())
                .noneMatch(c -> c.type() == HOUSE_NUMBER);
    }

    @Test
    void stripsReviewedDistrictButPreservesPlaceInBrand() {
        assertThat(normalize("Toà Newskyline Văn Quán Hà Đông").components())
                .anyMatch(c -> c.value().equals("Newskyline Văn Quán"));
        assertThat(normalize("Toà Mipec Long Biên").components())
                .anyMatch(c -> c.value().equals("Mipec Long Biên"));
    }

    @ParameterizedTest
    @CsvSource({"CC SỐ 10 HOA LƯ,10,Hoa Lư", "CC SỐ 131 TRẦN PHÚ,131,Trần Phú",
            "CC 3 NGUYỄN HUY TƯỞNG,3,Nguyễn Huy Tưởng", "TOÀ NHÀ 36 PHẠM HÙNG,36,Phạm Hùng"})
    void addressInsteadOfBuilding(String raw, String number, String street) {
        var result = normalize(raw);
        assertThat(result.components()).extracting(RecognizedComponent::type).containsExactly(HOUSE_NUMBER, STREET);
        assertThat(result.components()).extracting(RecognizedComponent::value).containsExactly(number, street);
        for (var c : result.components()) assertThat(raw.substring(c.rawStart(), c.rawEnd())).isEqualTo(c.raw());
    }

    @ParameterizedTest
    @CsvSource({
            "00367,TÒA B CC THĂNG LONG NUMBER ONE 287 KHUẤT DUY TIẾN,Thăng Long Number One,287,Khuất Duy Tiến",
            "00367,CĂN 2307 THÁP B CHUNG CƯ CENTRAL POINT 219 TRUNG KÍNH,Central Point,219,Trung Kính",
            "00331,P907 TOÀ B1 IMPERIAL PLAZA 360 GIẢI PHÓNG,Imperial Plaza,360,Giải Phóng",
            "00331,CC SKY CENTER 176 ĐỊNH CÔNG P510 B1,SKY Center,176,Định Công"
    })
    void splitsReviewedExamplesAcrossWards(String ward, String raw, String name, String number, String street) {
        var r = inWard(raw, ward);
        assertThat(r.status()).as(r.warnings().toString()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.components()).extracting(RecognizedComponent::value).contains(name, number, street);
        assertThat(r.components()).extracting(RecognizedComponent::type).contains(HOUSE_NUMBER, STREET);
        for (var c : r.components()) assertThat(raw.substring(c.rawStart(), c.rawEnd())).isEqualTo(c.raw());
    }

    @Test
    void evidenceNeedsExactPairAndPlausibleName() {
        assertThat(inWard("Toà Aurora Heights 176 Định Công", "00331").components())
                .extracting(RecognizedComponent::value).containsExactly("Aurora Heights", "176", "Định Công");
        for (String raw : java.util.List.of("Aurora Heights 177 Định Công", "Aurora Park 176 Định Công",
                "Aurora 7 176 Định Công", "Aurora Heights 287 Khuất Duy Tiến")) {
            assertThat(inWard("Toà " + raw, "00331").components()).noneMatch(c -> c.type() == HOUSE_NUMBER);
        }
    }

    @Test
    void preserveTowerCodeNextToRoad() {
        assertThat(normalize("Toà 34T Hoàng Đạo Thúy").components())
                .noneMatch(c -> c.type() == HOUSE_NUMBER);
    }

    @Test
    void callAtGateIsAnInstruction() {
        var result = normalize("BV NAM THĂNG LONG- ĐẾN CỔNG THÌ GỌI KH ĐÓN");
        assertThat(result.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(result.sideContents()).anyMatch(s -> s.text().equals("ĐẾN CỔNG THÌ GỌI KH ĐÓN"));
        assertThat(result.components()).extracting(RecognizedComponent::value).containsExactly("Nam Thăng Long");
    }

    @Test
    void towerCodeBeforeKnownProject() {
        assertThat(normalize("Toà R5A Royal City").components())
                .extracting(RecognizedComponent::value).containsExactly("R5A", "Royal City");
    }

    @Test
    void reviewedStreetOnlyRequiresFullName() {
        var r = inWard("Toà Sunshine Garden Dương Văn Bé", "00283");
        assertThat(r.components()).extracting(RecognizedComponent::type).containsExactly(BUILDING, STREET);
        assertThat(r.components()).extracting(RecognizedComponent::value).containsExactly("Sunshine Garden", "Dương Văn Bé");
        assertThat(inWard("Toà Khác Sunshine Garden Dương Văn Bé", "00283").components())
                .noneMatch(c -> c.type() == STREET);
    }

    @ParameterizedTest
    @ValueSource(strings = {"gọi KH đón", "đến lễ tân gọi KH xuống", "bấm chuông", "đến nơi gọi KH", "thì gọi KH đón"})
    void deliveryInstructionsStayOutsideBuilding(String instruction) {
        var r = normalize("Toà Thăng Long Number One " + instruction);
        assertThat(r.components()).anyMatch(c -> c.value().equals("Thăng Long Number One"));
        assertThat(r.sideContents()).anyMatch(s -> s.text().equals(instruction));
    }

    @Test
    void separatesAddressAfterProjectAndKeepsTower() {
        var r = normalize("Căn hộ 0210, Toà S1, Goldmark City 136 Hồ Tùng Mậu");
        assertThat(r.components()).extracting(RecognizedComponent::type)
                .containsSubsequence(BUILDING, URBAN_AREA, HOUSE_NUMBER, STREET);
        assertThat(r.components()).extracting(RecognizedComponent::value)
                .containsSubsequence("S1", "Goldmark City", "136", "Hồ Tùng Mậu");
    }

    @Test
    void distinguishesInferredStreetFromExplicitProject() {
        assertThat(normalize("P2601V2, HOMECITY, NGUYỄN CHÁNH").components())
                .anyMatch(c -> c.type() == STREET && c.value().equals("Nguyễn Chánh"));
        assertThat(normalize("Toà A1, Khu đô thị Nguyễn Chánh").components())
                .anyMatch(c -> c.type() == URBAN_AREA && c.value().equals("Nguyễn Chánh"));
        assertThat(normalize("Toà A1, Linh Đàm").components()).noneMatch(c -> c.type() == STREET);
    }

    @ParameterizedTest
    @CsvSource({
            "Home City,177,Trung Kính",
            "Mandarin Garden 2,99,Tân Mai",
            "Royal City,72,Nguyễn Trãi",
            "Diamond Residence,25,Lê Văn Lương",
            "HH2,90,Nguyễn Tuân",
            "Park 8,458,Minh Khai",
            "Summer 2,47,Nguyễn Tuân",
            "Vinaconex 1,289A,Khuất Duy Tiến",
            "Florence,28,Trần Hữu Dực"
    })
    void splitOnlyConfirmedSuffix(String name, String number, String street) {
        String raw = "Toà " + name + " " + number + " " + street;
        var r = normalize(raw);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.components()).extracting(RecognizedComponent::type).containsExactly(BUILDING, HOUSE_NUMBER, STREET);
        assertThat(r.components()).extracting(RecognizedComponent::value).containsExactly(name, number, street);
        for (var c : r.components()) assertThat(raw.substring(c.rawStart(), c.rawEnd())).isEqualTo(c.raw());
        assertThat(normalize(r.normalizedDetailAddress()).normalizedDetailAddress()).isEqualTo(r.normalizedDetailAddress());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Landmark 72 Phạm Hùng", "Gemek 2 An Khánh", "Licogi 13 Khuất Duy Tiến",
            "CTC 789 Mỹ Đình", "Park 12", "Cảnh Viên", "Khác 177 Trung Kính", "Home City 178 Trung Kính"})
    void keepAmbiguousNumbersAndProperNames(String name) {
        var r = normalize("Toà " + name);
        assertThat(r.components()).extracting(RecognizedComponent::type).doesNotContain(HOUSE_NUMBER);
        assertThat(r.components()).anyMatch(c -> c.type() == BUILDING && c.rawValue().equals(name));
    }

    @Test
    void keepExistingHouseAndStreet() {
        var r = normalize("Toà Home City 177 Trung Kính, Số 10, Đường Láng");
        assertThat(r.components()).filteredOn(c -> c.type() == HOUSE_NUMBER)
                .extracting(RecognizedComponent::value).containsExactly("10");
    }

    @Test
    void preserveLandmarkAsSideContent() {
        var r = normalize("Toà Vesta cạnh BigC Hà Đông");
        assertThat(r.components()).extracting(RecognizedComponent::value).containsExactly("Vesta");
        assertThat(r.sideContents()).extracting(SideContent::text).containsExactly("cạnh BigC Hà Đông");
        assertThat(r.warnings()).anyMatch(w -> w.code() == WarningCode.NON_ADDRESS_CONTENT);
    }

    @Test
    void preserveDeliveryNote() {
        var r = normalize("Toà Ecolife Tây Hồ đến gọi điện");
        assertThat(r.sideContents()).anyMatch(s -> s.kind() == SideContentKind.OPERATIONAL_NOTE);
        assertThat(r.components()).noneMatch(c -> c.value().contains("Gọi"));
    }

    @Test
    void removeSeparatorAfterBuildingName() {
        var r = normalize("Toà Pandora- 53 Triều Khúc");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.components()).extracting(RecognizedComponent::value).containsExactly("Pandora", "53", "Triều Khúc");
    }

    @Test
    void preserveStreetDestinationBeforeReferencedTower() {
        var r = normalize("Số 6 Đường Bưởi cạnh Toà N1106");
        assertThat(r.components()).extracting(RecognizedComponent::type).contains(HOUSE_NUMBER, STREET)
                .doesNotContain(BUILDING);
        assertThat(r.sideContents()).anyMatch(s -> s.text().contains("N1106"));
    }

    @Test
    void handleBracketedNote() {
        var r = normalize("Toà Vimeco Trung Hòa <cạnh Big C>");
        assertThat(r.components()).noneMatch(c -> c.value().contains("Big C"));
        assertThat(r.sideContents()).anyMatch(s -> s.text().equals("<cạnh Big C>"));
    }

    @Test
    void secondTowerIsOnlyALandmark() {
        var r = normalize("Toà A đối diện Toà 17T3");
        assertThat(r.components()).filteredOn(c -> c.type() == BUILDING)
                .extracting(RecognizedComponent::value).containsExactly("A");
        assertThat(r.sideContents()).anyMatch(s -> s.text().contains("17T3"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Toà Đối diện Mala Building", "Toà Mặt đường", "Toà Đằng sau trường tiểu học",
            "Đối diện Toà 17T3", "Gần chung cư Tecco"})
    void referenceIsNotDestination(String detail) {
        var r = normalize(detail);
        assertThat(r.components()).noneMatch(c -> c.type() == BUILDING || c.type() == TOWER);
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
    }
}
