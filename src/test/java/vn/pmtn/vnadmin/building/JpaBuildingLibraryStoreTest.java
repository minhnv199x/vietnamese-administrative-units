package vn.pmtn.vnadmin.building;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.building.entity.Building;
import vn.pmtn.vnadmin.building.repo.BuildingAliasRepository;
import vn.pmtn.vnadmin.building.repo.BuildingRepository;

class JpaBuildingLibraryStoreTest {
    @Test
    void creationRechecksTypeAndRejectsReversedParent() {
        var repo = mock(BuildingRepository.class);
        var store = new JpaBuildingLibraryStore(repo, mock(BuildingAliasRepository.class));
        var tower = new Building();
        tower.setBuildingType("BUILDING");
        tower.setWardCode("01");
        tower.setId(1);
        when(repo.findById(1)).thenReturn(Optional.of(tower));
        when(repo.findByWardKey(eq("01"), eq("gemek2"), any())).thenReturn(List.of(tower));
        when(repo.save(any(Building.class))).thenAnswer(call -> {
            Building saved = call.getArgument(0);
            saved.setId(2);
            return saved;
        });

        var complex = store.createCandidate("Gemek 2", "apartment_complex", "gemek2",
                "01", "Hà Nội", "01", "An Khánh", "Chung cư Gemek 2", "chung cu gemek 2", 1, "COMPLEX");
        assertThat(complex).isNotSameAs(tower);
        assertThat(complex.getBuildingType()).isEqualTo("COMPLEX");
        assertThat(complex.getParentBuildingId()).isNull();
        store.assignParentIfEmpty(complex, 1);
        assertThat(complex.getParentBuildingId()).isNull();
        verify(repo, times(1)).save(complex);
    }
}
