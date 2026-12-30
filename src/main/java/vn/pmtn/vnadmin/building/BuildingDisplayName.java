package vn.pmtn.vnadmin.building;

/** Form label from {@code building_type} + core {@code name}. Same formula as the DB virtual column. */
public final class BuildingDisplayName {

    private BuildingDisplayName() {}

    public static String of(String buildingType, String name) {
        String core = name == null ? "" : name;
        if (buildingType == null) return core;
        return switch (buildingType) {
            case "PROJECT" -> "KĐT " + core;
            case "COMPLEX" -> "Chung cư " + core;
            case "BUILDING" -> "Toà " + core;
            case "BLOCK" -> "Khối " + core;
            case "UNIT_BLOCK" -> "Đơn nguyên " + core;
            default -> core;
        };
    }
}
