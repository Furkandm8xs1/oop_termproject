package foodflow.domain;

import java.util.Objects;

/** Immutable delivery address value object holding district and street (SOLID SRP, BR-4). */
public final class DeliveryAddress {

    private final String district;
    private final String street;

    /** Creates an immutable delivery address with non-blank district and street. */
    public DeliveryAddress(String district, String street) {
        this.district = Texts.requireText(district, "District");
        this.street = Texts.requireText(street, "Street");
    }

    /** Returns the delivery district name. */
    public String district() {
        return district;
    }

    /** Returns the street address. */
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
