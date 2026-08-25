package vn.pmtn.vnadmin.api;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import vn.pmtn.vnadmin.gis.GisQueryService;

@RestController
@RequestMapping("/api/v1/gis")
public class GisController {

    private final GisQueryService gisQueryService;

    public GisController(GisQueryService gisQueryService) {
        this.gisQueryService = gisQueryService;
    }

    @GetMapping("/wards/{code}/geojson")
    public Map<String, Object> wardGeoJson(@PathVariable String code) {
        return gisQueryService.wardGeoJson(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "GIS ward not found"));
    }

    @GetMapping("/provinces/{code}/geojson")
    public Map<String, Object> provinceGeoJson(@PathVariable String code) {
        return gisQueryService.provinceGeoJson(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "GIS province not found"));
    }

    @GetMapping("/contains")
    public Map<String, Object> contains(@RequestParam double lat, @RequestParam double lon) {
        return gisQueryService.contains(lat, lon)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No ward contains point"));
    }
}
