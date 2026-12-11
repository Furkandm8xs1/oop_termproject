package foodflow.domain.model;

import foodflow.domain.Texts;

public final class DistrictDistance {

    private final String fromDistrict;
    private final String toDistrict;
    private final double distanceKm;

    public DistrictDistance(String fromDistrict, String toDistrict, double distanceKm) {
        this.fromDistrict = Texts.requireText(fromDistrict, "From district");
        this.toDistrict = Texts.requireText(toDistrict, "To district");
        if (distanceKm < 0) {
            throw new IllegalArgumentException("Distance cannot be negative.");
        }
        this.distanceKm = distanceKm;
    }

    public String fromDistrict() {
        return fromDistrict;
    }

    public String toDistrict() {
        return toDistrict;
    }

    public double distanceKm() {
        return distanceKm;
    }

    public boolean matches(String from, String to) {
        if (from == null || to == null) return false;
        String f = from.trim();
        String t = to.trim();
        return (fromDistrict.equalsIgnoreCase(f) && toDistrict.equalsIgnoreCase(t))
                || (fromDistrict.equalsIgnoreCase(t) && toDistrict.equalsIgnoreCase(f));
    }
}
