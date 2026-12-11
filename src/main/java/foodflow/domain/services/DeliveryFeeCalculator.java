package foodflow.domain.services;

import foodflow.domain.Texts;
import foodflow.domain.repositories.DistrictRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * GRASP (Pure Fabrication): Calculates delivery fees based on district distance and order subtotal.
 */
public final class DeliveryFeeCalculator {

    private static final BigDecimal BASE_FEE = new BigDecimal("15.00");
    private static final BigDecimal PER_KM_RATE = new BigDecimal("2.50");
    private static final BigDecimal FREE_DELIVERY_THRESHOLD = new BigDecimal("500.00");

    private final DistrictRepository districtRepository;

    public DeliveryFeeCalculator(DistrictRepository districtRepository) {
        this.districtRepository = Objects.requireNonNull(districtRepository, "DistrictRepository is required");
    }

    public BigDecimal calculate(String restaurantDistrict, String customerDistrict, BigDecimal subtotal) {
        Texts.requireText(restaurantDistrict, "Restaurant district");
        Texts.requireText(customerDistrict, "Customer district");
        if (subtotal == null || subtotal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Subtotal must be non-negative.");
        }
        if (subtotal.compareTo(FREE_DELIVERY_THRESHOLD) >= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        double distanceKm = districtRepository.distanceKm(restaurantDistrict, customerDistrict);
        BigDecimal distanceCharge = PER_KM_RATE.multiply(BigDecimal.valueOf(distanceKm));
        return BASE_FEE.add(distanceCharge).setScale(2, RoundingMode.HALF_UP);
    }
}
