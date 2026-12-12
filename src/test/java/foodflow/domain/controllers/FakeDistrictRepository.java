package foodflow.domain.controllers;

import java.util.ArrayList;
import java.util.List;

import foodflow.domain.model.District;
import foodflow.domain.repositories.DistrictRepository;

/** Two districts, Kadıköy and Beşiktaş: 2 km inside one district, 6.6 km between them. */
class FakeDistrictRepository implements DistrictRepository {

    private final List<District> districts = new ArrayList<>();

    FakeDistrictRepository() {
        districts.add(new District("Kadıköy", "İstanbul"));
        districts.add(new District("Beşiktaş", "İstanbul"));
    }

    @Override
    public District findByName(String name) {
        for (District district : districts) {
            if (sameName(district.name(), name)) {
                return district;
            }
        }
        return null;
    }

    @Override
    public boolean isKnownDistrict(String name) {
        return findByName(name) != null;
    }

    @Override
    public List<District> findAll() {
        return new ArrayList<>(districts);
    }

    @Override
    public double distanceKm(String fromDistrict, String toDistrict) {
        if (sameName(fromDistrict, toDistrict)) {
            return 2.0;
        }
        return 6.6;
    }

    private static boolean sameName(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        String first = a.replace("ı", "i").replace("ö", "o").replace("ş", "s").toLowerCase();
        String second = b.replace("ı", "i").replace("ö", "o").replace("ş", "s").toLowerCase();
        return first.equals(second);
    }
}
