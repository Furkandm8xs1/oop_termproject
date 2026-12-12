package foodflow.domain.model;

import foodflow.domain.Texts;
import java.util.Objects;

/**
 * Reference delivery district value object (F15, BR-4, BR-12).
 *
 * <p>GRASP Information Expert &amp; SOLID SRP: represents a known delivery district with case-insensitive equality.
 */
public final class District {

    private final String name;
    private final String city;

    /** Creates a delivery district with its name and city. */
    public District(String name, String city) {
        this.name = Texts.requireText(name, "District name");
        this.city = Texts.requireText(city, "City name");
    }

    /** Returns the district name. */
    public String name() {
        return name;
    }

    /** Returns the city name. */
    public String city() {
        return city;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof District district)) return false;
        return name.equalsIgnoreCase(district.name) && city.equalsIgnoreCase(district.city);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name.toLowerCase(), city.toLowerCase());
    }

    @Override
    public String toString() {
        return name + " (" + city + ")";
    }
}
