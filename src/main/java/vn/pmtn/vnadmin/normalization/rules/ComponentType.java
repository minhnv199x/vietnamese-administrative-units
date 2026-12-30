package vn.pmtn.vnadmin.normalization.rules;

import java.util.EnumSet;
import java.util.Set;

/** VADS detail-address component types. Output order comes from the rules file, not from this declaration. */
public enum ComponentType {
    UNIT("unit"),
    ROOM("room"),
    /** Hospital/clinic bed number ({@code Giường 55}, {@code Giường số 9}). */
    BED("bed"),
    KIOSK("kiosk"),
    FLOOR("floor"),
    STAIRCASE("staircase"),
    BLOCK("block"),
    TOWER("tower"),
    BUILDING("building"),
    ORGANIZATION("organization"),
    VILLA("villa"),
    TOWNHOUSE("townhouse"),
    PLOT("plot"),
    HOUSE_NUMBER("houseNumber"),
    LANE("lane"),
    ALLEY("alley"),
    /** Kilometer post on a road ({@code KM35 QL32} → {@code Km 35, Quốc lộ 32}); never a building code. */
    KILOMETER_MARKER("kilometerMarker"),
    STREET("street"),
    RESIDENTIAL_GROUP("residentialGroup"),
    HAMLET("hamlet"),
    RESIDENTIAL_AREA("residentialArea"),
    /** Named sub-area inside an urban complex (Vinhomes "Anh Đào", …) — not a building. */
    SUBDIVISION("subdivision"),
    URBAN_AREA("urbanArea"),
    INDUSTRIAL_ZONE("industrialZone"),
    FUNCTIONAL_ZONE("functionalZone"),
    LANDMARK("landmark");

    private static final Set<ComponentType> BUILDING_INTERNAL = EnumSet.of(UNIT, ROOM, BED, KIOSK, FLOOR, STAIRCASE,
            BLOCK);
    private static final Set<ComponentType> BUILDING_CONTEXT = EnumSet.of(UNIT, ROOM, BED, KIOSK, FLOOR, STAIRCASE,
            BLOCK, TOWER, BUILDING);
    private static final Set<ComponentType> STREET_CONTEXT = EnumSet.of(HOUSE_NUMBER, LANE, ALLEY, KILOMETER_MARKER);
    /** A house number written right before one of these is the street address of the whole place. */
    private static final Set<ComponentType> STREET_CHAIN = EnumSet.of(LANE, ALLEY, KILOMETER_MARKER, STREET);
    private static final Set<ComponentType> MULTIPLE_ALLOWED = EnumSet.of(LANE, ALLEY, ORGANIZATION, HAMLET);
    /** Contexts where a free span may still start with a tower code ({@code HH1A}, {@code K6}, {@code B01}). */
    private static final Set<ComponentType> TOWER_CODE_CONTEXT = EnumSet.of(UNIT, ROOM, BED, KIOSK, FLOOR, STAIRCASE,
            BLOCK, TOWER, BUILDING, VILLA, TOWNHOUSE);

    private final String jsonKey;

    ComponentType(String jsonKey) {
        this.jsonKey = jsonKey;
    }

    public String jsonKey() {
        return jsonKey;
    }

    /** Located inside a building (apartment, room, floor...). An unlabeled name right after one is a building name. */
    public boolean isBuildingInternal() {
        return BUILDING_INTERNAL.contains(this);
    }

    /** Presence of any of these confirms that short abbreviations like {@code T. 5} refer to building parts. */
    public boolean isBuildingContext() {
        return BUILDING_CONTEXT.contains(this);
    }

    /** An unlabeled name right after one of these is a street name. */
    public boolean opensStreetContext() {
        return STREET_CONTEXT.contains(this);
    }

    public boolean isStreetChain() {
        return STREET_CHAIN.contains(this);
    }

    /** Nested lanes/alleys and multiple organization lines are legitimate (VADS 2.3). */
    public boolean allowsMultiple() {
        return MULTIPLE_ALLOWED.contains(this);
    }

    /** After these, a leading building-code token + remaining name → Toà + khu đô thị. */
    public boolean allowsTowerCodeSplit() {
        return TOWER_CODE_CONTEXT.contains(this);
    }
}
