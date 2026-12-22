package vn.pmtn.vnadmin.normalization;

/**
 * Stable warning codes. {@link #blocksNormalized()} drives StatusEvaluator (plan v1.2.1 §3.3).
 */
public enum WarningCode {
    REDUNDANT_ADMIN_REMOVED(WarningLevel.INFO, false, null,
            "Địa chỉ chi tiết chứa đơn vị hành chính trùng với lựa chọn; đã loại bỏ."),
    LEGACY_ADMIN_DETECTED(WarningLevel.WARNING, false, null,
            "Phát hiện đơn vị hành chính trước sắp xếp; đã thay bằng đơn vị hiện hành theo wardCode."),
    ADMIN_INPUT_CONFLICT(WarningLevel.ERROR, true, "CONFIRM_ADMINISTRATIVE_AREA",
            "Đơn vị hành chính nhập vào khác phường/xã, tỉnh/thành đã chọn; kết quả dùng lựa chọn theo wardCode."),
    ADMIN_MAPPING_UNRESOLVED(WarningLevel.ERROR, true, "REQUEST_ADDRESS_CORRECTION",
            "Có tiền tố hành chính nhưng tên không có trong danh mục; đã loại khỏi địa chỉ chi tiết."),
    FULL_ADDRESS_MISMATCH(WarningLevel.ERROR, true, "REQUEST_ADDRESS_CORRECTION",
            "Phần chi tiết trong fullAddress khác detailAddress; đã dùng detailAddress."),
    ABBREVIATION_AMBIGUOUS(WarningLevel.WARNING, false, null,
            "Viết tắt có nhiều cách hiểu, không đủ ngữ cảnh để mở rộng."),
    SLASH_STRUCTURE_UNRESOLVED(WarningLevel.WARNING, false, null,
            "Chuỗi số có dấu '/' được giữ nguyên, chưa tách cấu trúc con."),
    HOUSE_NUMBER_AMBIGUOUS(WarningLevel.ERROR, true, "REQUEST_ADDRESS_CORRECTION",
            "Số nhà chưa xác định được cấu trúc hoặc chưa đủ để xác định vị trí."),
    UNIT_AMBIGUOUS(WarningLevel.ERROR, true, "REQUEST_ADDRESS_CORRECTION",
            "Không đủ căn cứ xác định căn hộ/phòng."),
    STREET_UNVERIFIED(WarningLevel.WARNING, false, null,
            "Tên đường suy theo vị trí, chưa đối chiếu danh mục đường."),
    BUILDING_UNVERIFIED(WarningLevel.WARNING, false, null,
            "Tên tòa nhà suy theo vị trí, chưa đối chiếu danh mục."),
    COMPONENT_VALUE_IMPURE(WarningLevel.ERROR, true, "REQUEST_ADDRESS_CORRECTION",
            "Giá trị thành phần chứa thông tin không thuộc tên định danh; chưa chuẩn hóa."),
    COMPONENT_TYPE_UNRESOLVED(WarningLevel.ERROR, true, "REQUEST_ADDRESS_CORRECTION",
            "Không xác định được loại thành phần; giữ nguyên."),
    COMPONENT_BOUNDARY_AMBIGUOUS(WarningLevel.ERROR, true, "REQUEST_ADDRESS_CORRECTION",
            "Có nhiều cách tách thành phần hợp lệ; giữ nguyên, không tự chọn."),
    DUPLICATE_COMPONENT(WarningLevel.ERROR, true, "REQUEST_ADDRESS_CORRECTION",
            "Thành phần địa chỉ xuất hiện nhiều lần."),
    DETAIL_ADDRESS_EMPTY(WarningLevel.ERROR, true, "REQUEST_ADDRESS_CORRECTION",
            "Địa chỉ chi tiết không còn nội dung sau khi loại phần hành chính."),
    LANDMARK_ONLY(WarningLevel.ERROR, true, "REQUEST_ADDRESS_CORRECTION",
            "Địa chỉ chi tiết chỉ có mốc địa danh, không đủ thành phần địa chỉ độc lập để chuẩn hóa."),
    PARENTHETICAL_NOTE_REMOVED(WarningLevel.INFO, false, null,
            "Đã loại phụ chú trong ngoặc; địa chỉ chuẩn hóa không giữ ghi chú."),
    INSTRUCTION_NOISE_REMOVED(WarningLevel.INFO, false, null,
            "Đã loại chỉ dẫn / từ định hướng không thuộc cấu trúc địa chỉ."),
    NON_ADDRESS_CONTENT(WarningLevel.ERROR, true, "REMOVE_NON_ADDRESS_CONTENT",
            "Đầu vào chứa ghi chú, chỉ dẫn hoặc nội dung không thuộc thông tin địa chỉ."),
    REQUIRED_COMPONENT_MISSING(WarningLevel.ERROR, true, "REQUEST_ADDRESS_CORRECTION",
            "Thiếu thành phần bắt buộc theo cấu hình nghiệp vụ.");

    private final WarningLevel level;
    private final boolean blocksNormalized;
    private final String suggestedAction;
    private final String message;

    WarningCode(WarningLevel level, boolean blocksNormalized, String suggestedAction, String message) {
        this.level = level;
        this.blocksNormalized = blocksNormalized;
        this.suggestedAction = suggestedAction;
        this.message = message;
    }

    public WarningLevel level() {
        return level;
    }

    public boolean blocksNormalized() {
        return blocksNormalized;
    }

    public String suggestedAction() {
        return suggestedAction;
    }

    public String message() {
        return message;
    }
}
