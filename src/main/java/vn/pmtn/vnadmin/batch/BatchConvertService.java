package vn.pmtn.vnadmin.batch;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import vn.pmtn.vnadmin.api.dto.ConvertRequest;
import vn.pmtn.vnadmin.api.dto.ConvertResponse;
import vn.pmtn.vnadmin.mapping.service.ConvertService;

@Service
public class BatchConvertService {

    private final ConvertService convertService;

    public BatchConvertService(ConvertService convertService) {
        this.convertService = convertService;
    }

    public List<ConvertResponse> convertCsv(MultipartFile file) throws Exception {
        List<ConvertResponse> results = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             CSVParser parser = CSVFormat.DEFAULT.builder()
                     .setHeader()
                     .setSkipHeaderRecord(true)
                     .setIgnoreEmptyLines(true)
                     .setTrim(true)
                     .build()
                     .parse(reader)) {
            for (CSVRecord record : parser) {
                ConvertRequest req = new ConvertRequest();
                if (record.isMapped("address") && notBlank(record.get("address"))) {
                    req.setAddress(record.get("address"));
                    req.setParseFirst(true);
                } else {
                    req.setParseFirst(false);
                    req.setLegacyProvinceCode(value(record, "legacyProvinceCode", "provinceCode"));
                    req.setLegacyDistrictCode(value(record, "legacyDistrictCode", "districtCode"));
                    req.setLegacyWardCode(value(record, "legacyWardCode", "wardCode"));
                }
                if (record.isMapped("lat") && notBlank(record.get("lat"))) {
                    req.setLat(Double.parseDouble(record.get("lat")));
                }
                if (record.isMapped("lon") && notBlank(record.get("lon"))) {
                    req.setLon(Double.parseDouble(record.get("lon")));
                }
                try {
                    results.add(convertService.convert(req));
                } catch (Exception ex) {
                    ConvertResponse err = new ConvertResponse();
                    err.setResolution("ERROR:" + ex.getMessage());
                    results.add(err);
                }
            }
        }
        return results;
    }

    private static String value(CSVRecord record, String... keys) {
        for (String key : keys) {
            if (record.isMapped(key) && notBlank(record.get(key))) {
                return record.get(key);
            }
        }
        return null;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
