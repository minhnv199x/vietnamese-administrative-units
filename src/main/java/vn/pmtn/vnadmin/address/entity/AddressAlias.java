package vn.pmtn.vnadmin.address.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "address_alias")
public class AddressAlias {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "address_id", nullable = false)
    private Integer addressId;

    @Column(name = "ward_code", nullable = false, length = 20)
    private String wardCode;

    @Column(name = "alias_raw", nullable = false, length = 500)
    private String aliasRaw;

    @Column(name = "raw_hash", nullable = false, length = 64)
    private String rawHash;

    @Column(nullable = false, length = 30)
    private String source = "API";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getAddressId() { return addressId; }
    public void setAddressId(Integer addressId) { this.addressId = addressId; }
    public String getWardCode() { return wardCode; }
    public void setWardCode(String wardCode) { this.wardCode = wardCode; }
    public String getAliasRaw() { return aliasRaw; }
    public void setAliasRaw(String aliasRaw) { this.aliasRaw = aliasRaw; }
    public String getRawHash() { return rawHash; }
    public void setRawHash(String rawHash) { this.rawHash = rawHash; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
