package foodflow.domain.repositories;

import java.util.List;
import foodflow.domain.model.District;

/**
 * Domain-owned repository interface for reference {@link District} and road-distance lookups.
 * GRASP (Protected Variations): Shields domain fee and dispatch rules from JSON file format.
 */
public interface DistrictRepository {
    District findByName(String name);
    boolean isKnownDistrict(String name);
    List<District> findAll();
    double distanceKm(String fromDistrict, String toDistrict);
}
