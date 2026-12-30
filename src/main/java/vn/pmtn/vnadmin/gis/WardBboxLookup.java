package vn.pmtn.vnadmin.gis;

@FunctionalInterface
public interface WardBboxLookup {

    WardBbox findByWardCode(String wardCode);
}
