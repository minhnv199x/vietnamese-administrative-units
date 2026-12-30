package vn.pmtn.vnadmin.building;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.building.entity.Building;

class BuildingDisplayNameTest {

    @Test
    void prefixesNameByBuildingType() {
        assertThat(BuildingDisplayName.of("COMPLEX", "Hbi")).isEqualTo("Chung cư Hbi");
        assertThat(BuildingDisplayName.of("BUILDING", "H1")).isEqualTo("Toà H1");
        assertThat(BuildingDisplayName.of("PROJECT", "Vinhome Smart City")).isEqualTo("KĐT Vinhome Smart City");
        assertThat(BuildingDisplayName.of("BLOCK", "A")).isEqualTo("Khối A");
        assertThat(BuildingDisplayName.of("UNIT_BLOCK", "3")).isEqualTo("Đơn nguyên 3");
    }

    @Test
    void unknownTypeKeepsBareName() {
        assertThat(BuildingDisplayName.of("OTHER", "Hbi")).isEqualTo("Hbi");
        assertThat(BuildingDisplayName.of(null, "Hbi")).isEqualTo("Hbi");
    }

    @Test
    void attachmentUsesDisplayNameFromTypeAndName() {
        Building complex = new Building();
        complex.setId(1);
        complex.setName("Hbi");
        complex.setBuildingType("COMPLEX");
        complex.setBuildingStatus("PENDING");
        complex.setLocationStatus("EMPTY");

        Building tower = new Building();
        tower.setId(3);
        tower.setName("CT2A");
        tower.setBuildingType("BUILDING");
        tower.setBuildingStatus("PENDING");
        tower.setLocationStatus("EMPTY");

        assertThat(BuildingAttachment.from(complex).displayName()).isEqualTo("Chung cư Hbi");
        assertThat(BuildingAttachment.from(tower).displayName()).isEqualTo("Toà CT2A");
    }
}
