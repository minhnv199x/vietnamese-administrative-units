package vn.pmtn.vnadmin.address;

import java.math.BigDecimal;
import vn.pmtn.vnadmin.address.entity.Address;

/** Address library hit returned by normalize. Lat/long only when location is VERIFIED. */
public record AddressAttachment(
        Integer addressId,
        Integer buildingId,
        String locationStatus,
        String locationSource,
        BigDecimal latitude,
        BigDecimal longitude) {

    static AddressAttachment from(Address address) {
        boolean verified = "VERIFIED".equals(address.getLocationStatus());
        return new AddressAttachment(
                address.getId(),
                address.getBuildingId(),
                address.getLocationStatus(),
                address.getLocationSource(),
                verified ? address.getLatitude() : null,
                verified ? address.getLongitude() : null);
    }
}
