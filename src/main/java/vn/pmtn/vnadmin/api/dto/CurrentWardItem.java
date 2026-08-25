package vn.pmtn.vnadmin.api.dto;

public class CurrentWardItem {

    private final String wardCode;
    private final String wardName;
    private final String provinceCode;
    private final String provinceName;
    private final String address;

    public CurrentWardItem(String wardCode, String wardName, String provinceCode, String provinceName) {
        this.wardCode = wardCode;
        this.wardName = wardName;
        this.provinceCode = provinceCode;
        this.provinceName = provinceName;
        this.address = wardName + ", " + provinceName;
    }

    public String getWardCode() {
        return wardCode;
    }

    public String getWardName() {
        return wardName;
    }

    public String getProvinceCode() {
        return provinceCode;
    }

    public String getProvinceName() {
        return provinceName;
    }

    public String getAddress() {
        return address;
    }
}
