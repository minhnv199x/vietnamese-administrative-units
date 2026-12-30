package vn.pmtn.vnadmin.address;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.address.entity.Address;

class AddressLibraryServiceTest {

    private InMemoryAddressLibraryStore store;
    private AddressLibraryService service;

    @BeforeEach
    void setUp() {
        store = new InMemoryAddressLibraryStore();
        service = new AddressLibraryService(store);
    }

    @Test
    void firstNormalizedHouseCreatesAddressWithNullCoords() {
        AddressAttachment att = service.resolve(req("12 ngo 95", "Số 12, Ngõ 95", true));

        assertThat(att.addressId()).isNotNull();
        assertThat(att.locationStatus()).isEqualTo("EMPTY");
        assertThat(att.latitude()).isNull();
        assertThat(att.longitude()).isNull();
        assertThat(store.addresses()).hasSize(1);
        assertThat(store.aliases()).hasSize(1);
    }

    @Test
    void unresolvedStillCreatesAddressByRawAndWard() {
        AddressAttachment att = service.resolve(req("nha co Lan gan uy ban", null, false));

        assertThat(att.addressId()).isNotNull();
        Address row = store.addresses().get(att.addressId());
        assertThat(row.getNormalizedAddress()).isNull();
        assertThat(row.getNormalizedHash()).isNull();
        assertThat(store.aliases()).hasSize(1);
    }

    @Test
    void twoRawsSameNormalizedShareOneAddressId() {
        AddressAttachment first = service.resolve(req("12 ngo 95 Vu Xuan Thieu", "Số 12, Ngõ 95, Vũ Xuân Thiều", true));
        AddressAttachment second = service.resolve(req("Số 12, ngõ 95, Vũ Xuân Thiều", "Số 12, Ngõ 95, Vũ Xuân Thiều", true));

        assertThat(second.addressId()).isEqualTo(first.addressId());
        assertThat(store.addresses()).hasSize(1);
        assertThat(store.aliases()).hasSize(2);
    }

    @Test
    void sameRawHitsAliasAndKeepsId() {
        AddressAttachment first = service.resolve(req("raw-A", "NORM-C", true));
        AddressAttachment again = service.resolve(req("raw-A", "NORM-C", true));

        assertThat(again.addressId()).isEqualTo(first.addressId());
        assertThat(store.addresses()).hasSize(1);
        assertThat(store.aliases()).hasSize(1);
    }

    @Test
    void enteringNormalizedStringHitsNormalizedHash() {
        AddressAttachment first = service.resolve(req("raw-A", "NORM-C", true));
        AddressAttachment byNorm = service.resolve(req("NORM-C", "NORM-C", true));

        assertThat(byNorm.addressId()).isEqualTo(first.addressId());
        assertThat(store.aliases()).hasSize(2);
    }

    @Test
    void ruleChangeSameRawUpdatesNormalizedWhenHashFree() {
        AddressAttachment first = service.resolve(req("raw-A", "NORM-B", true));
        AddressAttachment after = service.resolve(req("raw-A", "NORM-C", true));

        assertThat(after.addressId()).isEqualTo(first.addressId());
        Address row = store.addresses().get(first.addressId());
        assertThat(row.getNormalizedAddress()).isEqualTo("NORM-C");
        assertThat(row.getNormalizedHash()).isEqualTo(AddressHasher.normalizedHash("00199", "NORM-C"));
    }

    @Test
    void conflictPrefersVerifiedThenRaw() {
        AddressAttachment rawHit = service.resolve(req("raw-A", "NORM-B", true));
        AddressAttachment other = service.resolve(req("raw-E", "NORM-C", true));
        store.markVerified(other.addressId(), 21.0, 105.0);

        AddressAttachment chosen = service.resolve(req("raw-A", "NORM-C", true));

        assertThat(chosen.addressId()).isEqualTo(other.addressId());
        assertThat(store.findAlias("00199", AddressHasher.rawHash("00199", "raw-A")).getAddressId())
                .isEqualTo(other.addressId());
        assertThat(store.addresses().get(rawHit.addressId()).getNormalizedHash())
                .isEqualTo(AddressHasher.normalizedHash("00199", "NORM-B"));
    }

    @Test
    void conflictTiePrefersRawAndDoesNotOverwriteTakenHash() {
        AddressAttachment rawHit = service.resolve(req("raw-A", "NORM-B", true));
        service.resolve(req("raw-E", "NORM-C", true));

        AddressAttachment chosen = service.resolve(req("raw-A", "NORM-C", true));

        assertThat(chosen.addressId()).isEqualTo(rawHit.addressId());
        assertThat(store.addresses().get(rawHit.addressId()).getNormalizedAddress()).isEqualTo("NORM-B");
    }

    @Test
    void verifiedAddressReturnsLatLong() {
        AddressAttachment created = service.resolve(req("raw-A", "NORM-C", true));
        store.markVerified(created.addressId(), 21.028511, 105.854167);

        AddressAttachment hit = service.resolve(req("raw-A", "NORM-C", true));

        assertThat(hit.locationStatus()).isEqualTo("VERIFIED");
        assertThat(hit.latitude()).isEqualByComparingTo("21.028511");
        assertThat(hit.longitude()).isEqualByComparingTo("105.854167");
    }

    @Test
    void pendingAddressReturnsIdWithoutCoords() {
        AddressAttachment created = service.resolve(req("raw-A", "NORM-C", true));
        store.markPending(created.addressId(), 21.0, 105.0);

        AddressAttachment hit = service.resolve(req("raw-A", "NORM-C", true));

        assertThat(hit.addressId()).isEqualTo(created.addressId());
        assertThat(hit.locationStatus()).isEqualTo("PENDING");
        assertThat(hit.latitude()).isNull();
        assertThat(hit.longitude()).isNull();
    }

    @Test
    void unresolvedLaterNormalizedFillsHashOnSameId() {
        AddressAttachment unresolved = service.resolve(req("raw-A", null, false));
        AddressAttachment normalized = service.resolve(req("raw-A", "NORM-C", true));

        assertThat(normalized.addressId()).isEqualTo(unresolved.addressId());
        assertThat(store.addresses().get(unresolved.addressId()).getNormalizedAddress()).isEqualTo("NORM-C");
    }

    @Test
    void oldNormalizedInputStillJoinsIfItNormalizesToCurrentC() {
        AddressAttachment first = service.resolve(req("raw-A", "NORM-B", true));
        service.resolve(req("raw-A", "NORM-C", true));

        AddressAttachment fromB = service.resolve(req("NORM-B", "NORM-C", true));

        assertThat(fromB.addressId()).isEqualTo(first.addressId());
    }

    @Test
    void attachBuildingOverwritesPreviousLink() {
        AddressAttachment created = service.resolve(req("raw-A", "NORM-C", true));
        service.attachBuilding(created.addressId(), 3);
        AddressAttachment overwritten = service.attachBuilding(created.addressId(), 8);

        assertThat(overwritten.buildingId()).isEqualTo(8);
        assertThat(store.addresses().get(created.addressId()).getBuildingId()).isEqualTo(8);
    }

    private static AddressResolveRequest req(String raw, String normalized, boolean normalizedOk) {
        return new AddressResolveRequest(
                "01", "Thành phố Hà Nội", "00199", "Phường Láng",
                raw, normalized, "1.0.13", normalizedOk);
    }
}
