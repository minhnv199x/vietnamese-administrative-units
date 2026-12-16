package vn.pmtn.vnadmin.normalization.service;

public class InvalidWardCodeException extends RuntimeException {

    private final String wardCode;

    public InvalidWardCodeException(String wardCode) {
        super("wardCode không tồn tại trong danh mục hiện hành: " + wardCode);
        this.wardCode = wardCode;
    }

    public String getWardCode() {
        return wardCode;
    }
}
