package foodflow.domain.model;

import foodflow.domain.Texts;

/**
 * Symmetric road-distance entry between two districts in kilometres (F15, BR-12, BR-15).
 *
 * <p>GRASP Information Expert &amp; SOLID SRP: stores and matches undirected district pairs.
 */
public final class DistrictDistance {

    private final String fromDistrict;
    private final String toDistrict;
    private final double distanceKm;

    /** Creates a symmetric road-distance entry between two districts. */
    public DistrictDistance(String fromDistrict, String toDistrict, double distanceKm) {
        this.fromDistrict = Texts.requireText(fromDistrict, "From district");
        this.toDistrict = Texts.requireText(toDistrict, "To district");
        if (distanceKm < 0) {
            throw new IllegalArgumentException("Distance cannot be negative.");
        }
        this.distanceKm = distanceKm;
    }

    /** Returns the first endpoint district name. */
    public String fromDistrict() {
        return fromDistrict;
    }

    /** Returns the second endpoint district name. */
    public String toDistrict() {
        return toDistrict;
    }

    /** Returns the road distance in kilometres. */
    public double distanceKm() {
        return distanceKm;
    }

    /** Returns {@code true} if this entry connects the two districts in either direction. */
    public boolean matches(String from, String to) {
        if (from == null || to == null) return false;
        String f = from.trim();
        String t = to.trim();
        return (fromDistrict.equalsIgnoreCase(f) && toDistrict.equalsIgnoreCase(t))
                || (fromDistrict.equalsIgnoreCase(t) && toDistrict.equalsIgnoreCase(f));
    }
}
