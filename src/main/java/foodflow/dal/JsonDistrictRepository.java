package foodflow.dal;

import com.google.gson.JsonObject;
import foodflow.domain.model.District;
import foodflow.domain.model.DistrictDistance;
import foodflow.domain.repositories.DistrictRepository;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON-backed implementation of {@link DistrictRepository} reading immutable {@code data/districts.json}.
 *
 * <p>SOLID — DIP &amp; LSP: realizes the domain interface without embedding BR-12 fee math or BR-15 dispatch logic.
 */
public class JsonDistrictRepository implements DistrictRepository {

    // SOLID DIP & LSP: pure lookup repository for reference district and distance data.
    private final JsonFileStore store;
    private final DistrictJsonMapper mapper;
    private final Path referenceFile;
    private Map<String, District> districtsByName = new LinkedHashMap<>();
    private List<DistrictDistance> distances = new ArrayList<>();
    private double sameDistrictKm = 2.0;

    /** Creates a district repository backed by the given reference JSON file. */
    public JsonDistrictRepository(JsonFileStore store, DistrictJsonMapper mapper, Path referenceFile) {
        this.store = store;
        this.mapper = mapper;
        this.referenceFile = referenceFile;
    }

    /**
     * Loads and validates all districts and distances into local collections before committing (BR-18).
     */
    public void load() {
        JsonObject root = store.readRequired(referenceFile);
        double loadedSameKm = mapper.sameDistrictKmFromJson(root);
        List<District> loadedDistrictList = mapper.districtsFromJson(root);
        List<DistrictDistance> loadedDistances = mapper.distancesFromJson(root);

        Map<String, District> loadedMap = new LinkedHashMap<>();
        for (District district : loadedDistrictList) {
            String key = JsonFieldReader.normalizeKey(district.name());
            if (loadedMap.containsKey(key)) {
                throw new DataAccessException("Duplicate district name: '" + district.name() + "'.");
            }
            loadedMap.put(key, district);
        }

        for (DistrictDistance dist : loadedDistances) {
            String fromKey = JsonFieldReader.normalizeKey(dist.fromDistrict());
            String toKey = JsonFieldReader.normalizeKey(dist.toDistrict());
            if (!loadedMap.containsKey(fromKey) || !loadedMap.containsKey(toKey)) {
                throw new DataAccessException("Distance references unknown district: "
                        + dist.fromDistrict() + " - " + dist.toDistrict());
            }
        }

        this.sameDistrictKm = loadedSameKm;
        this.districtsByName = loadedMap;
        this.distances = loadedDistances;
    }

    @Override
    public District findByName(String name) {
        if (name == null) {
            return null;
        }
        return districtsByName.get(JsonFieldReader.normalizeKey(name));
    }

    @Override
    public boolean isKnownDistrict(String name) {
        return findByName(name) != null;
    }

    @Override
    public List<District> findAll() {
        return List.copyOf(new ArrayList<>(districtsByName.values()));
    }

    @Override
    public double distanceKm(String fromDistrict, String toDistrict) {
        if (fromDistrict == null || toDistrict == null) {
            throw new IllegalArgumentException("Both districts are required.");
        }
        String fromKey = JsonFieldReader.normalizeKey(fromDistrict);
        String toKey = JsonFieldReader.normalizeKey(toDistrict);

        if (!districtsByName.containsKey(fromKey)) {
            throw new IllegalArgumentException("Unknown district: '" + fromDistrict + "'.");
        }
        if (!districtsByName.containsKey(toKey)) {
            throw new IllegalArgumentException("Unknown district: '" + toDistrict + "'.");
        }
        if (fromKey.equals(toKey)) {
            return sameDistrictKm;
        }

        for (DistrictDistance entry : distances) {
            String a = JsonFieldReader.normalizeKey(entry.fromDistrict());
            String b = JsonFieldReader.normalizeKey(entry.toDistrict());
            if ((a.equals(fromKey) && b.equals(toKey)) || (a.equals(toKey) && b.equals(fromKey))) {
                return entry.distanceKm();
            }
        }
        throw new IllegalArgumentException("No distance found between '" + fromDistrict + "' and '" + toDistrict + "'.");
    }
}
