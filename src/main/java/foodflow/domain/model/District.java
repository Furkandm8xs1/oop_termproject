package foodflow.domain.model;

import foodflow.domain.Texts;
import java.util.Objects;

public final class District {

    private final String name;
    private final String city;

    public District(String name, String city) {
        this.name = Texts.requireText(name, "District name");
        this.city = Texts.requireText(city, "City name");
    }

    public String name() {
        return name;
    }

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
