package foodflow.domain.repositories;

import java.util.List;
import foodflow.domain.model.Courier;

/**
 * Domain-owned repository interface for {@link Courier} aggregates.
 * SOLID (DIP & ISP): Domain services and controllers depend only on this narrow interface;
 * the DAL implements JSON persistence.
 */
public interface CourierRepository {
    Courier findById(String courierId);
    List<Courier> findAll();
    void save(Courier courier);
}
