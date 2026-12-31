package vn.pmtn.vnadmin.normalization.parse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import vn.pmtn.vnadmin.normalization.RecognizedComponent;
import vn.pmtn.vnadmin.normalization.rules.VadsRulesException;
import vn.pmtn.vnadmin.normalization.text.Token;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/** Conservative boundaries inside an already recognized building value. */
final class BuildingBoundary {
    private static final Pattern NUMBER = Pattern.compile("[1-9][0-9]{1,3}[a-zA-Z]?");
    private static final Set<String> ADDRESSES = loadAddresses();
    private static final Set<String> HANOI_PAIRS = loadPairs();

    private static Set<String> loadPairs() {
        String path = "vads/numbered-streets.txt";
        Set<String> pairs = new HashSet<>();
        try {
            for (String line : new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8).lines().toList()) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] parts = line.split("[|]", -1);
                if (parts.length != 3 || !parts[0].matches("([0-9]{5}|[*])")
                        || !NUMBER.matcher(parts[1]).matches() || !parts[2].matches("[a-z]+( [a-z]+){1,4}")
                        || !pairs.add(line)) {
                    throw new VadsRulesException("Invalid or duplicate street evidence: " + line);
                }
            }
            return Set.copyOf(pairs);
        } catch (IOException e) {
            throw new VadsRulesException("Cannot read " + path, e);
        }
    }

    record Split(int nameTokens, boolean numbered) {}
    private static final Map<String, Split> REVIEWED = loadReviewed();

    private static Map<String, Split> loadReviewed() {
        String path = "vads/ward-building-boundaries.txt";
        Map<String, Split> rows = new HashMap<>();
        try {
            for (String line : new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8).lines().toList()) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] f = line.split("[|]", -1);
                if (f.length != 4 || !f[0].matches("[0-9]{5}") || f[1].isBlank() || f[3].isBlank()
                        || (!f[2].isEmpty() && !NUMBER.matcher(f[2]).matches())) {
                    throw new VadsRulesException("Invalid boundary: " + line);
                }
                String full = f[1] + (f[2].isEmpty() ? "" : " " + f[2]) + " " + f[3];
                String key = f[0] + "|" + full.toLowerCase(Locale.ROOT);
                if (rows.putIfAbsent(key, new Split(f[1].split(" ").length, !f[2].isEmpty())) != null) {
                    throw new VadsRulesException("Duplicate boundary: " + line);
                }
            }
            return Map.copyOf(rows);
        } catch (IOException e) {
            throw new VadsRulesException("Cannot read " + path, e);
        }
    }

    static Split reviewed(String ward, List<Token> tokens, int start, int end) {
        if (ward == null || end - start < 3) return null;
        return REVIEWED.get(ward + "|" + join(tokens, start, end).toLowerCase(Locale.ROOT));
    }

    private static Set<String> loadAddresses() {
        String resource = "vads/building-street-boundaries.txt";
        Set<String> keys = new HashSet<>();
        try {
            for (String line : new ClassPathResource(resource).getContentAsString(StandardCharsets.UTF_8).lines().toList()) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] fields = line.split("\\|", -1);
                if (fields.length != 4 || fields[1].isBlank() || fields[3].isBlank()
                        || !NUMBER.matcher(fields[2]).matches()
                        || !keys.add(key(fields[0], fields[1], fields[2], fields[3]))) {
                    throw new VadsRulesException("Invalid or duplicate building boundary: " + line);
                }
            }
            // Explicit variants like Home City and Homecity may collapse to the same key.
            Set<String> compact = new HashSet<>();
            for (String entry : keys) {
                String[] fields = entry.split("[|]", -1);
                fields[1] = fields[1].replace(" ", "");
                compact.add(String.join("|", fields));
            }
            return Set.copyOf(compact);
        } catch (IOException e) {
            throw new VadsRulesException("Cannot read " + resource, e);
        }
    }

    // Only unlabelled, inferred names after a building in Hanoi are eligible.
    private static final Set<String> HANOI_STREETS = Set.of(
            "nguyen chanh", "nguyen tuan", "nguyen co thach", "le van luong",
            "hoang dao thuy", "tran quy kien", "tran binh", "pham hung",
            "nguyen huy tuong", "pham van dong", "ho tung mau", "nguyen trai",
            "to huu", "vu trong phung", "le duc tho", "tran duy hung", "khuat duy tien");

    static boolean isStreet(String province, String name) {
        return "01".equals(province) && HANOI_STREETS.contains(VadsText.foldKey(name));
    }

    // Additional street names only apply next to a number. Never treat these as
    // street evidence after an arbitrary brand (many also denote a locality).
    private static final Set<String> NUMBER_STREETS = Set.of(
            "hoa lu", "tran phu", "doi nhan", "luong yen", "nguyen cong hoan", "le ngoc han",
            "le van thiem", "vu pham ham", "chu van an", "vu tong phan", "linh nam",
            "tran nguyen dan", "pham huy thong", "phan chu trinh noi dai", "chinh kinh",
            "mac thai to", "xuan dieu", "nguyen duc canh", "lo duc", "nguyen thi thap",
            "kim giang", "xuan thuy", "minh khai", "le trong tan", "lang ha", "tran quoc vuong",
            "nguyen tri phuong", "kim nguu", "nguyen ngoc vu", "dam quang trung", "khuong trung",
            "ham nghi", "nguy nhu kontum", "nguy nhu kon tum", "vu mien", "ton that thuyet",
            "huynh thuc khang", "de la thanh", "giai phong", "thai thinh", "nguyen luong bang",
            "lac trung", "nguyen co thach", "duong dinh nghe", "le thanh nghi", "nguyen phong sac");

    static boolean numberedStreet(String province, String street) {
        return isStreet(province, street)
                || ("01".equals(province) && NUMBER_STREETS.contains(VadsText.foldKey(street)));
    }

    private static String key(String province, String name, String number, String street) {
        return province + "|" + VadsText.foldKey(name) + "|" + number.toLowerCase(Locale.ROOT)
                + "|" + VadsText.foldKey(street);
    }

    // Named tuples take priority over statistical evidence. Only the number and street
    // are inferred here, never the identity of a project or its administrative unit.
    static int houseIndex(List<Token> tokens, int start, int end, String province, String ward, boolean infer) {
        for (int i = end - 3; i > start && i >= end - 6; i--) {
            String number = tokens.get(i).text();
            if (!NUMBER.matcher(number).matches()) continue;
            String street = join(tokens, i + 1, end);
            for (int j = i - 1; j >= start && j >= i - 6; j--) {
                String name = join(tokens, j, i).replace(" ", "");
                if (ADDRESSES.contains(key(province, name, number, street))) return i;
            }
            if (!infer || !"01".equals(province) || ward == null) continue;
            String suffix = "|" + number.toLowerCase(Locale.ROOT) + "|" + VadsText.foldKey(street);
            boolean local = HANOI_PAIRS.contains(ward + suffix);
            if (!local && !HANOI_PAIRS.contains("*" + suffix)) continue;
            String prefix = VadsText.foldKey(join(tokens, start, i));
            if (!prefix.matches("[a-z]+( [a-z]+)*") || prefix.replace(" ", "").length() < 4) continue;
            if (!local && !prefix.contains(" ")) continue;
            if (prefix.matches(".*(?:^| )(landmark|licogi|ctc|park|gemek|so|ngo|ngach|duong|pho|tang|phong|toa|khoi|lo|can|sanh|cong|nha|khac)$")) continue;
            return i;
        }
        return -1;
    }

    private static String join(List<Token> tokens, int start, int end) {
        StringBuilder result = new StringBuilder();
        for (int i = start; i < end; i++) result.append(tokens.get(i).text()).append(' ');
        return result.toString().trim();
    }

    static boolean precededByRelation(List<Token> tokens, int start) {
        if (start == 0) return false;
        String last = tokens.get(start - 1).bare();
        if (last.equalsIgnoreCase("cạnh") || last.equalsIgnoreCase("gần")) return true;
        if (start < 2) return false;
        String previous = tokens.get(start - 2).bare();
        return (previous.equalsIgnoreCase("đối") && last.equalsIgnoreCase("diện"))
                || (previous.equalsIgnoreCase("đằng") && last.equalsIgnoreCase("sau"));
    }

    static boolean hasCompleteDestination(List<RecognizedComponent> components, int before) {
        boolean number = false;
        boolean street = false;
        for (var component : components) {
            if (component.inputIndex() >= before) continue;
            switch (component.type()) {
                case BUILDING, TOWER -> { return true; }
                case HOUSE_NUMBER -> number = true;
                case STREET -> street = !component.value().matches("(?iu).*(?:gần|cạnh|đối diện|đằng sau)$");
                default -> { }
            }
        }
        return number && street;
    }

    static boolean operational(List<Token> tokens, int i, int end) {
        String word = tokens.get(i).bare();
        if (i + 1 >= end) return false;
        String next = tokens.get(i + 1).bare();
        if (i + 2 < end && (word.equalsIgnoreCase("thì") || word.equalsIgnoreCase("qua"))
                && next.equalsIgnoreCase("gọi") && tokens.get(i + 2).bare().equalsIgnoreCase("kh")) return true;
        if (i + 2 < end && word.equalsIgnoreCase("đến") && next.equalsIgnoreCase("nơi")
                && tokens.get(i + 2).bare().equalsIgnoreCase("gọi")) return true;
        if (i + 4 < end && word.equalsIgnoreCase("cứ") && next.equalsIgnoreCase("lên")
                && tokens.get(i + 2).bare().equalsIgnoreCase("thẳng")
                && tokens.get(i + 3).bare().equalsIgnoreCase("bấm")
                && tokens.get(i + 4).bare().equalsIgnoreCase("chuông")) return true;
        if (word.equalsIgnoreCase("bấm") && next.equalsIgnoreCase("chuông")) return true;
        if (word.equalsIgnoreCase("gọi") && next.equalsIgnoreCase("kh")) return true;
        return word.equalsIgnoreCase("đến") && (next.equalsIgnoreCase("gọi")
                || (next.equalsIgnoreCase("lễ") && i + 3 < end
                    && tokens.get(i + 2).bare().equalsIgnoreCase("tân")
                    && tokens.get(i + 3).bare().equalsIgnoreCase("gọi")));
    }

    // Keep accents here: "Cảnh" in a proper name must never be read as "cạnh".
    static int noteIndex(List<Token> tokens, int start, int end) {
        for (int i = start; i < end; i++) {
            String word = tokens.get(i).bare().toLowerCase(Locale.ROOT);
            if (word.startsWith("<") && tokens.get(end - 1).text().endsWith(">")) word = word.substring(1);
            if (operational(tokens, i, end)) return i;
            if (word.equals("cạnh") || word.equals("gần")) return i;
            if (i + 1 < end) {
                String next = tokens.get(i + 1).bare();
                if ((word.equals("đối") && next.equalsIgnoreCase("diện"))
                        || (word.equals("đằng") && next.equalsIgnoreCase("sau"))
                        || (word.equals("mặt") && next.equalsIgnoreCase("đường") && i == start)) return i;
            }
        }
        return -1;
    }
}
