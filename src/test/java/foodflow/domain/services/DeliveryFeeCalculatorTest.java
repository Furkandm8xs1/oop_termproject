package foodflow.domain.services;

import foodflow.dal.DistrictJsonMapper;
import foodflow.dal.JsonDistrictRepository;
import foodflow.dal.JsonFileStore;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for BR-12 distance-based delivery fees using the worked examples from the Iteration 2 Brief.
 */
class DeliveryFeeCalculatorTest {

    @Test
    void computesWorkedExamplesFromBrief_BR12() {
        JsonDistrictRepository districts = new JsonDistrictRepository(
                new JsonFileStore(), new DistrictJsonMapper(), Path.of("data/districts.json"));
        districts.load();

        DeliveryFeeCalculator calculator = new DeliveryFeeCalculator(districts);

        // Same district: 2.0 km -> 15.00 + 2 * 7.00 = 29.00 TL
        assertEquals(new BigDecimal("29.00"), calculator.calculateFee("Kadıköy", "Kadıköy"));

        // Üsküdar -> Kadıköy: 5.2 km -> 6 started km -> 15.00 + 6 * 7.00 = 57.00 TL
        assertEquals(new BigDecimal("57.00"), calculator.calculateFee("Üsküdar", "Kadıköy"));

        // Beşiktaş -> Kadıköy: 9.5 km -> 10 started km -> 15.00 + 10 * 7.00 = 85.00 TL
        assertEquals(new BigDecimal("85.00"), calculator.calculateFee("Beşiktaş", "Kadıköy"));
    }

    @Test
    void rejectsZeroOrNegativeDistance() {
        JsonDistrictRepository districts = new JsonDistrictRepository(
                new JsonFileStore(), new DistrictJsonMapper(), Path.of("data/districts.json"));
        districts.load();

        DeliveryFeeCalculator calculator = new DeliveryFeeCalculator(districts);
        assertThrows(IllegalArgumentException.class, () -> calculator.startedKilometres(0.0));
        assertThrows(IllegalArgumentException.class, () -> calculator.startedKilometres(-3.0));
    }
}
