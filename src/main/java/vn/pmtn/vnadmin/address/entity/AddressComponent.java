package vn.pmtn.vnadmin.address.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "address_component")
public class AddressComponent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "address_id", nullable = false)
    private Integer addressId;

    @Column(name = "ward_code", nullable = false, length = 20)
    private String wardCode;

    @Column(name = "component_type", nullable = false, length = 40)
    private String componentType;

    @Column(name = "building_id")
    private Integer buildingId;

    @Column(nullable = false)
    private int seq;

    @Column(length = 80)
    private String label;

    @Column(length = 255)
    private String value;

    @Column(nullable = false, length = 500)
    private String text;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getAddressId() { return addressId; }
    public void setAddressId(Integer addressId) { this.addressId = addressId; }
    public String getWardCode() { return wardCode; }
    public void setWardCode(String wardCode) { this.wardCode = wardCode; }
    public String getComponentType() { return componentType; }
    public Integer getBuildingId() { return buildingId; }
    public void setBuildingId(Integer buildingId) { this.buildingId = buildingId; }
    public void setComponentType(String componentType) { this.componentType = componentType; }
    public int getSeq() { return seq; }
    public void setSeq(int seq) { this.seq = seq; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
}
