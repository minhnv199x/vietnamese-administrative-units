package vn.pmtn.vnadmin.gis;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class GisQueryService implements WardBboxLookup {

    private final JdbcTemplate jdbcTemplate;

    public GisQueryService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public WardBbox findByWardCode(String wardCode) {
        if (wardCode == null || wardCode.isBlank()) {
            return null;
        }
        try {
            List<String> rows = jdbcTemplate.query(
                    "SELECT ST_AsText(bbox) FROM gis_wards WHERE ward_code = ?",
                    (rs, rowNum) -> rs.getString(1),
                    wardCode);
            return rows.stream().findFirst().map(WardBbox::fromWkt).orElse(null);
        } catch (Exception ex) {
            return null;
        }
    }

    public Optional<String> findWardCodeContaining(double lat, double lon, List<String> candidateWardCodes) {
        if (candidateWardCodes == null || candidateWardCodes.isEmpty()) {
            return Optional.empty();
        }
        try {
            String placeholders = String.join(",", candidateWardCodes.stream().map(c -> "?").toList());
            String sql = """
                    SELECT ward_code FROM gis_wards
                    WHERE ward_code IN (%s)
                      AND ST_Contains(geom, ST_GeomFromText(CONCAT('POINT(', ?, ' ', ?, ')'), 4326))
                    LIMIT 1
                    """.formatted(placeholders);
            Object[] args = new Object[candidateWardCodes.size() + 2];
            for (int i = 0; i < candidateWardCodes.size(); i++) {
                args[i] = candidateWardCodes.get(i);
            }
            args[candidateWardCodes.size()] = lat;
            args[candidateWardCodes.size() + 1] = lon;
            List<String> rows = jdbcTemplate.query(sql, (rs, rowNum) -> rs.getString(1), args);
            return rows.stream().findFirst();
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    public Optional<Map<String, Object>> wardGeoJson(String wardCode) {
        String sql = """
                SELECT ward_code, area_km2, ST_AsGeoJSON(geom) AS geojson
                FROM gis_wards WHERE ward_code = ?
                """;
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, wardCode);
        return rows.stream().findFirst();
    }

    public Optional<Map<String, Object>> provinceGeoJson(String provinceCode) {
        String sql = """
                SELECT province_code, area_km2, ST_AsGeoJSON(geom) AS geojson
                FROM gis_provinces WHERE province_code = ?
                """;
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, provinceCode);
        return rows.stream().findFirst();
    }

    public Optional<Map<String, Object>> contains(double lat, double lon) {
        String sql = """
                SELECT w.ward_code, w.area_km2, p.code AS province_code, p.full_name AS province_name,
                       wd.full_name AS ward_name
                FROM gis_wards w
                JOIN wards wd ON wd.code = w.ward_code
                JOIN provinces p ON p.code = wd.province_code
                WHERE ST_Contains(w.geom, ST_GeomFromText(CONCAT('POINT(', ?, ' ', ?, ')'), 4326))
                LIMIT 1
                """;
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, lat, lon);
        return rows.stream().findFirst();
    }
}
