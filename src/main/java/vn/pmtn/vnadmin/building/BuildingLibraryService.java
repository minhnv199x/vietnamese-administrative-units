package vn.pmtn.vnadmin.building;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import vn.pmtn.vnadmin.building.entity.Building;
import vn.pmtn.vnadmin.normalization.ComponentValueGate;
import vn.pmtn.vnadmin.normalization.DuplicateComponentResolver;
import vn.pmtn.vnadmin.normalization.NormalizationResult;
import vn.pmtn.vnadmin.normalization.RecognizedComponent;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/**
 * After VADS normalize: lookup/create building entities and link parent/child
 * when the same request mentions cluster / tower / block / unit.
 * <p>
 * Match order (same ward): (1) exact normalized alias → (2) core {@code match_key},
 * both restricted to the inferred building type and compatible parent context.
 */
@Service
public class BuildingLibraryService {

    static final String ROLE_BUILDING_ACCESS = "building_access";

    static final int RANK_URBAN = 10;
    static final int RANK_COMPLEX = 20;
    static final int RANK_TOWER = 30;
    static final int RANK_BLOCK = 40;
    static final int RANK_UNIT = 50;
    static final int MAX_BUILDING_NAME_LENGTH = 40;

    private static final Pattern NOISE_TOKEN = Pattern.compile("\\b(tower|thap)\\b");
    private static final Pattern GLUED_NOISE = Pattern.compile("(tower|thap)");

    private final BuildingLibraryStore store;

    public BuildingLibraryService(BuildingLibraryStore store) {
        this.store = store;
    }

    /**
     * @return map keyed by the same {@link RecognizedComponent} instances from {@code result}
     */
    public Map<RecognizedComponent, BuildingAttachment> resolveAfterNormalize(NormalizationResult result) {
        Map<RecognizedComponent, BuildingAttachment> out = new IdentityHashMap<>();
        if (result == null || result.selected() == null || result.components() == null) {
            return out;
        }
        for (RecognizedComponent c : result.components()) {
            if (ComponentValueGate.inspect(c, null).isPresent()) {
                return out;
            }
        }

        SelectedAdministrativeUnit selected = result.selected();
        String wardCode = selected.wardCode();
        String wardName = selected.wardFullName();
        String provinceCode = selected.provinceCode();
        String provinceName = selected.provinceFullName();

        List<Node> nodes = new ArrayList<>();
        for (RecognizedComponent c : result.components()) {
            Node n = toNode(c);
            if (n == null) continue;
            if (isOverlongName(c.value())) continue;
            // Suppress the identity only. Component classification must survive a rejected link.
            if (n.rank <= RANK_TOWER && c.value() != null
                    && c.value().matches("(?iu)^số +[0-9]+(?:-[0-9]+)?[a-z]? +.+")) continue;
            nodes.add(n);
        }
        nodes.sort(Comparator.comparingInt((Node n) -> n.rank).thenComparingInt(n -> n.component.inputIndex()));

        List<Resolved> resolved = new ArrayList<>();
        for (Node n : nodes) {
            Building parent = nearestParent(resolved, n.rank);
            Integer parentId = parent == null ? null : parent.getId();
            if (parentId != null && !validParent(store, wardCode, n.rank, parentId)) parentId = null;
            if (n.rank >= RANK_BLOCK && parentId == null) {
                continue;
            }
            // Numeric towers are local to an explicit parent, never a ward-wide identity.
            boolean numberedTower = n.rank == RANK_TOWER && parentId != null
                    && n.component.value().matches("[1-9][0-9]?")
                    && ("Toà".equalsIgnoreCase(n.component.label()) || "Tháp".equalsIgnoreCase(n.component.label()))
                    && "COMPLEX".equals(parent.getBuildingType());
            if (!numberedTower && !isUsableMatchKey(n.matchKey, n.rank)) {
                continue;
            }

            MatchOutcome outcome = match(wardCode, n, parentId);
            if (outcome.ambiguous) {
                continue;
            }

            Building chosen = outcome.building;
            if (chosen != null) {
                if (parentId != null && chosen.getParentBuildingId() != null
                        && !parentId.equals(chosen.getParentBuildingId())) {
                    continue;
                }
                store.ensureAlias(chosen, n.aliasRaw, n.aliasNorm, n.role);
                store.touchUsage(chosen);
                if (parentId != null && canHaveParent(chosen)) {
                    store.assignParentIfEmpty(chosen, parentId);
                }
                out.put(n.component, BuildingAttachment.from(chosen));
                resolved.add(new Resolved(n.rank, chosen));
                continue;
            }

            Building created = store.createCandidate(
                    n.component.value(), n.role, n.matchKey,
                    provinceCode, provinceName, wardCode, wardName,
                    n.aliasRaw, n.aliasNorm, canHaveParent(n.buildingType) ? parentId : null, n.buildingType);
            out.put(n.component, BuildingAttachment.from(created));
            resolved.add(new Resolved(n.rank, created));
        }
        return out;
    }

    private MatchOutcome match(String wardCode, Node n, Integer parentId) {
        List<Building> rawAlias = sameType(store.findByAliasNormalized(wardCode, n.aliasNorm), n.buildingType);
        List<Building> aliasHits = filterByParent(rawAlias, parentId, n.rank);
        MatchOutcome aliasOutcome = decide(aliasHits, parentId, n.rank);
        if (aliasOutcome != null) return aliasOutcome;
        if (!rawAlias.isEmpty() && parentId == null && !picksStrongestWithoutParent(n.rank)) {
            return MatchOutcome.conflict();
        }

        List<Building> rawKey = sameType(store.findByMatchKey(wardCode, n.matchKey), n.buildingType);
        List<Building> keyHits = filterByParent(rawKey, parentId, n.rank);
        if (keyHits.isEmpty()) {
            if (!rawKey.isEmpty() && parentId == null && !picksStrongestWithoutParent(n.rank)) {
                return MatchOutcome.conflict();
            }
            return MatchOutcome.none();
        }
        MatchOutcome keyOutcome = decide(keyHits, parentId, n.rank);
        return keyOutcome != null ? keyOutcome : MatchOutcome.conflict();
    }

    private static MatchOutcome decide(List<Building> hits, Integer parentId, int rank) {
        if (hits == null || hits.isEmpty()) return null;
        if (distinctIds(hits) == 1) return MatchOutcome.hit(hits.get(0));
        if (parentId == null && picksStrongestWithoutParent(rank)) {
            Building strongest = chooseStrongest(hits);
            return strongest == null ? MatchOutcome.conflict() : MatchOutcome.hit(strongest);
        }
        Building chosen = chooseHit(hits);
        if (chosen != null) return MatchOutcome.hit(chosen);
        return MatchOutcome.conflict();
    }

    static List<Building> sameType(List<Building> hits, String type) {
        return hits.stream().filter(hit -> type.equals(hit.getBuildingType())).toList();
    }

    static int rankOf(String type) {
        if (type == null) return -1;
        return switch (type) {
            case "PROJECT" -> RANK_URBAN;
            case "COMPLEX" -> RANK_COMPLEX;
            case "BUILDING" -> RANK_TOWER;
            case "BLOCK" -> RANK_BLOCK;
            case "UNIT_BLOCK" -> RANK_UNIT;
            default -> -1;
        };
    }

    // Strictly decreasing ranks bound traversal even if legacy rows contain cycles.
    static boolean validParent(BuildingLibraryStore store, String ward, int childRank, Integer id) {
        if (ward == null || ward.isBlank() || id == null) return false;
        while (id != null) {
            Building parent = store.findById(id);
            if (parent == null || !ward.equals(parent.getWardCode())) return false;
            int rank = rankOf(parent.getBuildingType());
            if (rank < 0 || rank >= childRank) return false;
            childRank = rank;
            id = parent.getParentBuildingId();
        }
        return true;
    }

    static boolean picksStrongestWithoutParent(int rank) {
        return rank == RANK_URBAN || rank == RANK_COMPLEX || rank == RANK_TOWER;
    }

    /** KĐT / PROJECT is the top of the building tree and never takes a parent. */
    static boolean canHaveParent(String buildingType) {
        return buildingType != null && !"PROJECT".equals(buildingType);
    }

    static boolean canHaveParent(Building building) {
        return building != null && canHaveParent(building.getBuildingType());
    }

    /**
     * Parent filter. Request with no parent prefers orphans; if none remain, KĐT / chung cư / toà
     * keep parented duplicates so {@link #chooseStrongest} can pick one. Request with parent P
     * keeps buildings whose parent is P or still null.
     */
    static List<Building> filterByParent(List<Building> hits, Integer parentId) {
        return filterByParent(hits, parentId, RANK_TOWER);
    }

    static List<Building> filterByParent(List<Building> hits, Integer parentId, int rank) {
        if (hits == null || hits.isEmpty()) return List.of();
        if (parentId != null) {
            return hits.stream()
                    .filter(b -> b.getParentBuildingId() == null || parentId.equals(b.getParentBuildingId()))
                    .toList();
        }
        List<Building> orphans = hits.stream()
                .filter(b -> b.getParentBuildingId() == null)
                .toList();
        if (!orphans.isEmpty()) return orphans;
        if (hits.size() == 1) return hits;
        if (picksStrongestWithoutParent(rank)) return hits;
        return List.of();
    }

    static Building chooseStrongest(List<Building> hits) {
        if (hits == null || hits.isEmpty()) return null;
        return hits.stream()
                .min(Comparator
                        .comparing((Building b) -> "VERIFIED".equals(b.getBuildingStatus()) ? 0 : 1)
                        .thenComparing(Building::getUsageCount, Comparator.reverseOrder())
                        .thenComparing(Building::getId, Comparator.nullsLast(Integer::compareTo)))
                .orElse(null);
    }

    static Building nearestParent(List<Resolved> resolved, int childRank) {
        Building best = null;
        int bestRank = -1;
        for (Resolved r : resolved) {
            if (r.rank < childRank && r.rank > bestRank) {
                bestRank = r.rank;
                best = r.building;
            }
        }
        return best;
    }

    /**
     * Prefer a single VERIFIED hit; otherwise the oldest PENDING (stable idempotency when duplicates exist).
     * If multiple VERIFIED share the same key, leave unresolved (true ambiguity).
     */
    static Building chooseHit(List<Building> hits) {
        if (hits == null || hits.isEmpty()) return null;
        if (hits.size() == 1) return hits.get(0);

        List<Building> verified = hits.stream()
                .filter(b -> "VERIFIED".equals(b.getBuildingStatus()))
                .sorted(Comparator.comparing(Building::getId))
                .toList();
        if (verified.size() == 1) return verified.get(0);
        if (verified.size() > 1) return null;

        return hits.stream()
                .filter(b -> "PENDING".equals(b.getBuildingStatus()))
                .min(Comparator.comparing(Building::getId))
                .orElse(null);
    }

    /** Shared by componentList and address_component. */
    public static String componentTypeOf(RecognizedComponent component, BuildingAttachment attachment) {
        String type = buildingTypeOf(component, attachment);
        if (type != null) return type;
        return ROLE_BUILDING_ACCESS.equals(DuplicateComponentResolver.semanticRole(component))
                ? "BUILDING_ACCESS" : component.type().name();
    }

    /** Prefer the linked entity's type. A missing link must not erase a recognized complex or project. */
    public static String buildingTypeOf(RecognizedComponent component, BuildingAttachment attachment) {
        if (attachment != null && attachment.buildingType() != null && !attachment.buildingType().isBlank()) {
            return attachment.buildingType();
        }
        Node node = toNode(component);
        return node == null ? null : node.buildingType();
    }

    static Node toNode(RecognizedComponent c) {
        if (c == null) return null;
        String role = DuplicateComponentResolver.semanticRole(c);
        if (ROLE_BUILDING_ACCESS.equals(role)) return null;

        int rank;
        String buildingType;
        String matchRole;
        switch (c.type()) {
            case URBAN_AREA -> {
                rank = RANK_URBAN;
                buildingType = "PROJECT";
                matchRole = "urban_area";
            }
            case BUILDING, TOWER -> {
                if ("apartment_complex".equals(role)) {
                    rank = RANK_COMPLEX;
                    buildingType = "COMPLEX";
                    matchRole = role;
                } else {
                    rank = RANK_TOWER;
                    buildingType = "BUILDING";
                    matchRole = role;
                }
            }
            case BLOCK -> {
                // A long description after "khối" must not create a block identity.
                if (c.value() != null && c.value().trim().split(" +").length >= 4) return null;
                rank = RANK_BLOCK;
                buildingType = "BLOCK";
                matchRole = "block";
            }
            case STAIRCASE -> {
                rank = RANK_UNIT;
                buildingType = "UNIT_BLOCK";
                matchRole = staircaseRole(c);
            }
            default -> {
                return null;
            }
        }

        String matchKey = buildingMatchKey(c.value());
        String aliasRaw = aliasRaw(c);
        return new Node(c, rank, matchRole, matchKey, aliasRaw, aliasNormalized(aliasRaw), buildingType);
    }

    private static String staircaseRole(RecognizedComponent c) {
        String label = VadsText.fold(c.label() == null ? "" : c.label());
        if (label.contains("don nguyen")) return "unit_block";
        return "staircase";
    }

    static boolean isLibraryComponent(RecognizedComponent c) {
        return toNode(c) != null && !isOverlongName(c == null ? null : c.value());
    }

    static boolean isOverlongName(String value) {
        return value != null && value.trim().length() > MAX_BUILDING_NAME_LENGTH;
    }

    static String aliasRaw(RecognizedComponent c) {
        if (c.text() != null && !c.text().isBlank()) return c.text().trim();
        if (c.raw() != null && !c.raw().isBlank()) return c.raw().trim();
        return c.value();
    }

    static String aliasNormalized(String aliasRaw) {
        return DuplicateComponentResolver.compareKey(aliasRaw);
    }

    static String buildingMatchKey(String value) {
        String key = DuplicateComponentResolver.compareKey(value);
        if (key.isEmpty()) return key;
        key = NOISE_TOKEN.matcher(key).replaceAll(" ");
        key = key.replaceAll("\\s+", " ").trim();
        key = key.replace(" ", "");
        key = GLUED_NOISE.matcher(key).replaceAll("");
        return key;
    }

    static boolean isUsableMatchKey(String matchKey) {
        return isUsableMatchKey(matchKey, RANK_TOWER);
    }

    static boolean isUsableMatchKey(String matchKey, int rank) {
        if (matchKey == null || matchKey.isBlank()) return false;
        if (rank >= RANK_BLOCK) {
            return matchKey.chars().anyMatch(ch -> Character.isLetterOrDigit(ch));
        }
        if (rank >= RANK_TOWER) {
            // Toà B / tháp A are real locatable towers even with a 1-letter code.
            return matchKey.chars().anyMatch(Character::isLetter);
        }
        if (matchKey.length() < 2) return false;
        return matchKey.chars().anyMatch(Character::isLetter);
    }

    private static int distinctIds(List<Building> hits) {
        return (int) hits.stream().map(Building::getId).distinct().count();
    }

    /**
     * One locatable building for the address: tower if present, else complex, else urban project.
     * Block/unit stay internal unless nothing coarser was resolved. Two entities at the chosen rank → null.
     */
    public BuildingAttachment selectPrimary(NormalizationResult result,
                                            Map<RecognizedComponent, BuildingAttachment> attachments) {
        if (result == null || attachments == null || attachments.isEmpty()) return null;
        int[] order = {RANK_TOWER, RANK_COMPLEX, RANK_URBAN, RANK_BLOCK, RANK_UNIT};
        for (int rank : order) {
            List<BuildingAttachment> atRank = new ArrayList<>();
            for (RecognizedComponent c : result.components()) {
                Node n = toNode(c);
                if (n == null || n.rank != rank) continue;
                BuildingAttachment a = attachments.get(c);
                if (a != null) atRank.add(a);
            }
            if (atRank.isEmpty()) continue;
            long distinct = atRank.stream().map(BuildingAttachment::buildingId).distinct().count();
            if (distinct != 1) return null;
            return atRank.get(0);
        }
        return null;
    }

    public BuildingAttachment findAttachment(Integer buildingId) {
        Building building = store.findById(buildingId);
        return building == null ? null : BuildingAttachment.from(building);
    }

    public List<BuildingAttachment> attachmentsInOrder(NormalizationResult result) {
        Map<RecognizedComponent, BuildingAttachment> map = resolveAfterNormalize(result);
        List<BuildingAttachment> list = new ArrayList<>();
        for (RecognizedComponent c : result.components()) {
            BuildingAttachment a = map.get(c);
            if (a != null) list.add(a);
        }
        return list;
    }

    record Node(RecognizedComponent component, int rank, String role, String matchKey,
                String aliasRaw, String aliasNorm, String buildingType) {}

    record Resolved(int rank, Building building) {}

    record MatchOutcome(Building building, boolean ambiguous) {
        static MatchOutcome hit(Building b) { return new MatchOutcome(b, false); }
        static MatchOutcome none() { return new MatchOutcome(null, false); }
        static MatchOutcome conflict() { return new MatchOutcome(null, true); }
    }
}
