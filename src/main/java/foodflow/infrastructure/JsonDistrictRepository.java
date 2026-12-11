package foodflow.infrastructure;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import foodflow.domain.Texts;
import foodflow.domain.model.District;
import foodflow.domain.model.DistrictDistance;
import foodflow.domain.repositories.DistrictRepository;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class JsonDistrictRepository implements DistrictRepository {

    private final List<District> districts = new ArrayList<>();
    private final List<DistrictDistance> distances = new ArrayList<>();
    private final double sameDistrictKm;

    public JsonDistrictRepository(Path file) {
        Gson gson = new Gson();
        FileDto dto;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            dto = gson.fromJson(reader, FileDto.class);
        } catch (IOException e) {
            throw new DataLoadException("Cannot read district data file: " + file, e);
        } catch (JsonParseException e) {
            throw new DataLoadException("District data is not valid JSON: " + e.getMessage(), e);
        }
        if (dto == null || dto.districts == null) {
            throw new DataLoadException("District data must contain a 'districts' array.");
        }
        this.sameDistrictKm = dto.sameDistrictKm != null ? dto.sameDistrictKm : 2.0;
        for (String name : dto.districts) {
            districts.add(new District(name, "İstanbul"));
        }
        if (dto.distances != null) {
            for (DistanceDto dist : dto.distances) {
                distances.add(new DistrictDistance(dist.a, dist.b, dist.km));
            }
        }
    }

    @Override
    public District findByName(String name) {
        String target = Texts.normalize(name);
        for (District d : districts) {
            if (Texts.normalize(d.name()).equals(target)) {
                return d;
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
        return List.copyOf(districts);
    }

    @Override
    public double distanceKm(String fromDistrict, String toDistrict) {
        if (Texts.normalize(fromDistrict).equals(Texts.normalize(toDistrict))) {
            return sameDistrictKm;
        }
        for (DistrictDistance dd : distances) {
            if (dd.matches(fromDistrict, toDistrict)) {
                return dd.distanceKm();
            }
        }
        return 10.0;
    }

    private static class FileDto {
        List<String> districts;
        Double sameDistrictKm;
        List<DistanceDto> distances;
    }

    private static class DistanceDto {
        String a;
        String b;
        double km;
    }
}
