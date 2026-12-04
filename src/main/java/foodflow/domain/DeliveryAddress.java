package foodflow.domain;

import java.util.Objects;

/** A delivery address: district and street. Immutable. */
public final class DeliveryAddress {

    private final String district;
    private final String street;

    public DeliveryAddress(String district, String street) {
        this.district = Texts.requireText(district, "District");
        this.street = Texts.requireText(street, "Street");
    }

    public String district() {
        return district;
    }

    public String street() {
        return street;
    }

    @Override
    public String toString() {
        return district + ", " + street;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof DeliveryAddress)) {
            return false;
        }
        DeliveryAddress other = (DeliveryAddress) obj;
        return district.equals(other.district) && street.equals(other.street);
    }

    @Override
    public int hashCode() {
        return Objects.hash(district, street);
    }
}
