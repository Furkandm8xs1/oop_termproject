package foodflow.domain.services;

import foodflow.domain.Texts;
import foodflow.domain.repositories.DistrictRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Calculates distance-based delivery fees (F15, BR-12):
 * {@code 15.00 TL + 7.00 TL * ceil(distanceKm)}.
 *
 * <p>GRASP — Pure Fabrication; SOLID — DIP &amp; OCP: keeps road-distance lookups and
 * fee math out of {@code Cart} and {@code Order}.
 */
public final class DeliveryFeeCalculator {

    // GRASP Pure Fabrication & SOLID DIP: computes BR-12 fee through the DistrictRepository interface.
    public static final BigDecimal BASE_FEE = new BigDecimal("15.00");
    public static final BigDecimal PER_STARTED_KM_FEE = new BigDecimal("7.00");

    private final DistrictRepository districtRepository;

    /** Creates a delivery fee calculator backed by the given district repository. */
    public DeliveryFeeCalculator(DistrictRepository districtRepository) {
        this.districtRepository = Objects.requireNonNull(districtRepository, "DistrictRepository is required");
    }

    /** Calculates the BR-12 delivery fee between the restaurant's district and the delivery district. */
    public BigDecimal calculateFee(String restaurantDistrict, String deliveryDistrict) {
        Texts.requireText(restaurantDistrict, "Restaurant district");
        Texts.requireText(deliveryDistrict, "Delivery district");

        double distanceKm = districtRepository.distanceKm(restaurantDistrict, deliveryDistrict);
        int startedKm = startedKilometres(distanceKm);
        BigDecimal distanceCharge = PER_STARTED_KM_FEE.multiply(BigDecimal.valueOf(startedKm));
        return BASE_FEE.add(distanceCharge).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Backward-compatible overload used by {@code CustomerController}; delegates to {@link #calculateFee}.
     */
    public BigDecimal calculate(String restaurantDistrict, String customerDistrict, BigDecimal subtotal) {
        if (subtotal == null || subtotal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Subtotal must be non-negative.");
        }
        return calculateFee(restaurantDistrict, customerDistrict);
    }

    /** Rounds a positive distance in kilometres up to the number of started kilometres (BR-12). */
    public int startedKilometres(double distanceKm) {
        if (distanceKm <= 0.0) {
            throw new IllegalArgumentException("Distance must be positive.");
        }
        return (int) Math.ceil(distanceKm);
    }
}
