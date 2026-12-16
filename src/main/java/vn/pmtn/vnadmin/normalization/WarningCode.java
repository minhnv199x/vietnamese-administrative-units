package vn.pmtn.vnadmin.normalization;

public enum WarningCode {
    REDUNDANT_ADMIN_REMOVED(WarningLevel.INFO,
            "Địa chỉ chi tiết chứa đơn vị hành chính trùng với lựa chọn; đã loại bỏ."),
    LEGACY_ADMIN_DETECTED(WarningLevel.WARNING,
            "Phát hiện đơn vị hành chính trước sắp xếp; đã thay bằng đơn vị hiện hành theo wardCode."),
    ADMIN_INPUT_CONFLICT(WarningLevel.WARNING,
            "Đơn vị hành chính nhập vào khác phường/xã, tỉnh/thành đã chọn; kết quả dùng lựa chọn theo wardCode."),
    ADMIN_MAPPING_UNRESOLVED(WarningLevel.WARNING,
            "Có tiền tố hành chính nhưng tên không có trong danh mục; đã loại khỏi địa chỉ chi tiết."),
    FULL_ADDRESS_MISMATCH(WarningLevel.INFO,
            "Phần chi tiết trong fullAddress khác detailAddress; đã dùng detailAddress."),
    ABBREVIATION_AMBIGUOUS(WarningLevel.WARNING,
            "Viết tắt có nhiều cách hiểu, không đủ ngữ cảnh để mở rộng."),
    SLASH_STRUCTURE_UNRESOLVED(WarningLevel.WARNING,
            "Chuỗi số có dấu '/' được giữ nguyên, chưa tách cấu trúc con."),
    HOUSE_NUMBER_AMBIGUOUS(WarningLevel.WARNING,
            "Số nhà chưa xác định được cấu trúc hoặc chưa đủ để xác định vị trí."),
    STREET_UNVERIFIED(WarningLevel.WARNING,
            "Tên đường suy theo vị trí, chưa đối chiếu danh mục đường."),
    BUILDING_UNVERIFIED(WarningLevel.WARNING,
            "Tên tòa nhà suy theo vị trí, chưa đối chiếu danh mục."),
    COMPONENT_TYPE_UNRESOLVED(WarningLevel.WARNING,
            "Không xác định được loại thành phần; giữ nguyên."),
    COMPONENT_BOUNDARY_AMBIGUOUS(WarningLevel.WARNING,
            "Có nhiều cách tách thành phần hợp lệ; giữ nguyên, không tự chọn."),
    DUPLICATE_COMPONENT(WarningLevel.WARNING,
            "Thành phần địa chỉ xuất hiện nhiều lần."),
    DETAIL_ADDRESS_EMPTY(WarningLevel.WARNING,
            "Địa chỉ chi tiết không còn nội dung sau khi loại phần hành chính."),
    LANDMARK_ONLY(WarningLevel.INFO,
            "Địa chỉ chi tiết chỉ có mốc địa danh."),
    PARENTHETICAL_NOTE_REMOVED(WarningLevel.INFO,
            "Đã loại phụ chú trong ngoặc; địa chỉ chuẩn hóa không giữ ghi chú."),
    INSTRUCTION_NOISE_REMOVED(WarningLevel.INFO,
            "Đã loại chỉ dẫn / từ định hướng không thuộc cấu trúc địa chỉ.");

    private final WarningLevel level;
    private final String message;

    WarningCode(WarningLevel level, String message) {
        this.level = level;
        this.message = message;
    }

    public WarningLevel level() {
        return level;
    }

    public String message() {
        return message;
    }
}
