package vn.pmtn.vnadmin.gis;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WardBboxTest {

    @Test
    void swapsLatLonStorageIntoLonLatBboxAndCenter() {
        WardBbox bbox = WardBbox.fromStoredEnvelope(
                20.955372, 105.663925,
                21.011152, 105.742777);

        assertThat(bbox.bbox()).isEqualTo("105.663925,20.955372,105.742777,21.011152");
        assertThat(bbox.latitude()).isEqualTo(20.983262);
        assertThat(bbox.longitude()).isEqualTo(105.703351);
    }

    @Test
    void fromWktReadsStoredLatLonPolygon() {
        WardBbox bbox = WardBbox.fromWkt(
                "POLYGON((20.955372 105.663925,21.011152 105.663925,21.011152 105.742777,20.955372 105.742777,20.955372 105.663925))");

        assertThat(bbox.bbox()).isEqualTo("105.663925,20.955372,105.742777,21.011152");
        assertThat(bbox.latitude()).isEqualTo(20.983262);
        assertThat(bbox.longitude()).isEqualTo(105.703351);
    }

    @Test
    void keepsStandardLonLatEnvelope() {
        WardBbox bbox = WardBbox.fromStoredEnvelope(
                105.663925, 20.955372,
                105.742777, 21.011152);

        assertThat(bbox.bbox()).isEqualTo("105.663925,20.955372,105.742777,21.011152");
        assertThat(bbox.latitude()).isEqualTo(20.983262);
        assertThat(bbox.longitude()).isEqualTo(105.703351);
    }
}
