package vn.pmtn.vnadmin.building;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.building.entity.Building;

/** Unit helpers for match-key / create gates (full A–I suite lives in {@link BuildingLibraryPhase1AcceptanceTest}). */
class BuildingLibraryServiceTest {

    @Test
    void buildingMatchKeyCollapsesNoiseAndSpacing() {
        assertThat(BuildingLibraryService.buildingMatchKey("Gemek 2")).isEqualTo("gemek2");
        assertThat(BuildingLibraryService.buildingMatchKey("GEMEK2")).isEqualTo("gemek2");
        assertThat(BuildingLibraryService.buildingMatchKey("Gemek TOWER 2")).isEqualTo("gemek2");
        assertThat(BuildingLibraryService.buildingMatchKey("Gemek TOWER2")).isEqualTo("gemek2");
        assertThat(BuildingLibraryService.buildingMatchKey("Gemek tháp 2")).isEqualTo("gemek2");
    }

    @Test
    void usableMatchKeyRequiresLetterAndMinLength() {
        assertThat(BuildingLibraryService.isUsableMatchKey("")).isFalse();
        assertThat(BuildingLibraryService.isUsableMatchKey("2")).isFalse();
        assertThat(BuildingLibraryService.isUsableMatchKey("a")).isTrue();
        assertThat(BuildingLibraryService.isUsableMatchKey("a", BuildingLibraryService.RANK_COMPLEX)).isFalse();
        assertThat(BuildingLibraryService.isUsableMatchKey("a2")).isTrue();
        assertThat(BuildingLibraryService.isUsableMatchKey("ct1")).isTrue();
        assertThat(BuildingLibraryService.isUsableMatchKey("gemek2")).isTrue();
    }

    @Test
    void aliasNormalizedFoldsCallingForm() {
        assertThat(BuildingLibraryService.aliasNormalized("Toà Gemek 2")).isEqualTo("toa gemek 2");
        assertThat(BuildingLibraryService.aliasNormalized("Chung cư Gemek 2")).isEqualTo("chung cu gemek 2");
    }

    @Test
    void strongestPrefersVerifiedThenUsageThenOldestId() {
        Building pendingHigh = building(1, "PENDING", 50, 2014);
        Building verifiedLow = building(2, "VERIFIED", 1, 4309);
        Building pendingHigherId = building(3, "PENDING", 50, 2014);

        assertThat(BuildingLibraryService.chooseStrongest(List.of(pendingHigh, verifiedLow)))
                .isSameAs(verifiedLow);
        assertThat(BuildingLibraryService.chooseStrongest(List.of(pendingHigh, pendingHigherId)))
                .isSameAs(pendingHigh);
    }

    @Test
    void complexWithoutParentKeepsParentedDuplicates() {
        Building a = building(2116, "PENDING", 55, 2014);
        Building b = building(36486, "PENDING", 3, 4309);

        assertThat(BuildingLibraryService.filterByParent(List.of(a, b), null,
                BuildingLibraryService.RANK_COMPLEX))
                .containsExactly(a, b);
        assertThat(BuildingLibraryService.filterByParent(List.of(a, b), null,
                BuildingLibraryService.RANK_TOWER))
                .containsExactly(a, b);
    }

    @Test
    void noParentStillPrefersOrphansForComplex() {
        Building orphan = building(10, "PENDING", 1, null);
        Building child = building(11, "PENDING", 99, 2014);

        assertThat(BuildingLibraryService.filterByParent(List.of(orphan, child), null,
                BuildingLibraryService.RANK_COMPLEX))
                .containsExactly(orphan);
    }

    private static Building building(int id, String status, long usage, Integer parentId) {
        Building b = new Building();
        b.setId(id);
        b.setBuildingStatus(status);
        b.setUsageCount(usage);
        b.setParentBuildingId(parentId);
        return b;
    }
}
