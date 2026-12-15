package vn.pmtn.vnadmin.catalog.repo;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.pmtn.vnadmin.api.dto.CurrentWardItem;
import vn.pmtn.vnadmin.catalog.entity.Ward;

public interface WardRepository extends JpaRepository<Ward, String> {

    List<Ward> findByProvinceCodeOrderByCodeAsc(String provinceCode);

    @Query("""
            SELECT new vn.pmtn.vnadmin.api.dto.CurrentWardItem(
                w.code, w.fullName, p.code, p.fullName)
            FROM Ward w
            JOIN Province p ON w.provinceCode = p.code
            WHERE (:q IS NULL OR :q = ''
                OR LOWER(w.code) = LOWER(:q)
                OR LOWER(w.name) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(w.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(p.name) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY w.code ASC
            """)
    Page<CurrentWardItem> searchCurrentWards(@Param("q") String q, Pageable pageable);
}
