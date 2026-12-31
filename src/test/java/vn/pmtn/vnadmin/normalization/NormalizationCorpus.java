package vn.pmtn.vnadmin.normalization;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.stream.IntStream;
import org.apache.commons.csv.CSVFormat;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import vn.pmtn.vnadmin.VietnameseAdministrativeUnitsApplication;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.service.InvalidWardCodeException;
import vn.pmtn.vnadmin.normalization.service.SelectedAdministrativeUnitResolver;

/** Offline comparison with the test classpath. Arguments: input CSV and output JSONL. */
public final class NormalizationCorpus {
    record Row(String detail, String full, SelectedAdministrativeUnit unit) {}
    record Snapshot(String status, String detail, String full, String partial, List<String> parts,
                    List<String> warnings, List<String> unresolved) {}

    static Snapshot evaluate(VadsAddressNormalizer engine, Row row) {
        if (row.unit == null) return new Snapshot("INVALID_WARD", null, null, null, List.of(), List.of(), List.of());
        var r = engine.normalize(row.detail, row.full, row.unit);
        return new Snapshot(r.status().name(), r.normalizedDetailAddress(), r.normalizedAddress(),
                r.trustedDetailAddress(), r.components().stream().map(c -> c.type() + "=" + c.value()).toList(),
                r.warnings().stream().map(w -> w.code() + "=" + w.text()).toList(),
                r.unresolved().stream().map(u -> u.reason() + "=" + u.text()).toList());
    }

    public static void main(String[] args) throws Exception {
        var mapper = new ObjectMapper();
        try (var context = new SpringApplicationBuilder(VietnameseAdministrativeUnitsApplication.class)
                .web(WebApplicationType.NONE).profiles("local")
                .run("--spring.datasource.hikari.read-only=true", "--spring.jpa.hibernate.ddl-auto=none",
                        "--spring.sql.init.mode=never", "--logging.level.root=ERROR", "--spring.main.banner-mode=off");
             var input = Files.newBufferedReader(Path.of(args[0]));
             var csv = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build().parse(input);
             var out = Files.newBufferedWriter(Path.of(args[1]))) {
            var engine = context.getBean(VadsAddressNormalizer.class);
            var resolver = context.getBean(SelectedAdministrativeUnitResolver.class);
            var units = new HashMap<String, SelectedAdministrativeUnit>();
            var batch = new ArrayList<Row>();
            int total = 0;
            var records = csv.iterator();
            while (records.hasNext()) {
                batch.clear();
                while (batch.size() < 4096 && records.hasNext()) {
                    var record = records.next();
                    var code = record.get("wardcode");
                    if (!units.containsKey(code)) {
                        try {
                            units.put(code, resolver.resolve(code));
                        } catch (InvalidWardCodeException invalid) {
                            units.put(code, null);
                        }
                    }
                    batch.add(new Row(record.get(0), record.get(1), units.get(code)));
                }
                var results = IntStream.range(0, batch.size()).parallel()
                        .mapToObj(i -> evaluate(engine, batch.get(i))).toList();
                for (var result : results) {
                    out.write(mapper.writeValueAsString(result));
                    out.newLine();
                }
                total += batch.size();
                if (total % 40960 == 0) System.out.println(total);
            }
            System.out.println("Processed " + total);
        }
    }
}