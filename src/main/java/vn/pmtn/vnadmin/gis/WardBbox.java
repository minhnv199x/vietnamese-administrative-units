package vn.pmtn.vnadmin.gis;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ward bounding box in {@code minLon,minLat,maxLon,maxLat} plus the bbox center.
 * {@code gis_wards.bbox} in this catalog is stored as {@code lat lon}; standard GIS
 * {@code lon lat} envelopes are also accepted.
 */
public record WardBbox(String bbox, double latitude, double longitude) {

    private static final Pattern NUMBER = Pattern.compile("[-+]?\\d*\\.?\\d+(?:[eE][-+]?\\d+)?");

    public static WardBbox fromStoredEnvelope(double minX, double minY, double maxX, double maxY) {
        return fromCorners(minX, minY, maxX, maxY);
    }

    public static WardBbox fromWkt(String wkt) {
        if (wkt == null || wkt.isBlank()) {
            return null;
        }
        Matcher matcher = NUMBER.matcher(wkt);
        List<Double> nums = new ArrayList<>();
        while (matcher.find()) {
            nums.add(Double.parseDouble(matcher.group()));
        }
        if (nums.size() < 4 || nums.size() % 2 != 0) {
            return null;
        }
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < nums.size(); i += 2) {
            double x = nums.get(i);
            double y = nums.get(i + 1);
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
        }
        return fromCorners(minX, minY, maxX, maxY);
    }

    private static WardBbox fromCorners(double minX, double minY, double maxX, double maxY) {
        boolean swapped = looksLikeLatLon(minX, minY) || looksLikeLatLon(maxX, maxY);
        double minLon = swapped ? Math.min(minY, maxY) : Math.min(minX, maxX);
        double maxLon = swapped ? Math.max(minY, maxY) : Math.max(minX, maxX);
        double minLat = swapped ? Math.min(minX, maxX) : Math.min(minY, maxY);
        double maxLat = swapped ? Math.max(minX, maxX) : Math.max(minY, maxY);
        double latitude = round7((minLat + maxLat) / 2.0);
        double longitude = round7((minLon + maxLon) / 2.0);
        String bbox = plain(minLon) + "," + plain(minLat) + "," + plain(maxLon) + "," + plain(maxLat);
        return new WardBbox(bbox, latitude, longitude);
    }

    private static boolean looksLikeLatLon(double x, double y) {
        return x >= 7.0 && x <= 24.5 && y >= 102.0 && y <= 110.5;
    }

    private static double round7(double value) {
        return Math.round(value * 10_000_000d) / 10_000_000d;
    }

    private static String plain(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
