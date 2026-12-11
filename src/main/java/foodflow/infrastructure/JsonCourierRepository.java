package foodflow.infrastructure;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import foodflow.domain.model.Courier;
import foodflow.domain.repositories.CourierRepository;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JsonCourierRepository implements CourierRepository {

    private final Path file;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().serializeNulls().create();
    private final Map<String, Courier> couriers = new LinkedHashMap<>();

    public JsonCourierRepository(Path file) {
        this.file = file;
        loadFromFile();
    }

    private void loadFromFile() {
        if (!Files.exists(file)) {
            return;
        }
        FileDto dto;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            dto = gson.fromJson(reader, FileDto.class);
        } catch (IOException e) {
            throw new DataLoadException("Cannot read courier data file: " + file, e);
        } catch (JsonParseException e) {
            throw new DataLoadException("Courier data is not valid JSON: " + e.getMessage(), e);
        }
        if (dto != null && dto.couriers != null) {
            for (CourierDto c : dto.couriers) {
                Courier courier = new Courier(c.id, c.name, c.email, c.currentDistrict);
                if (c.activeOrderNumber != null) {
                    courier.assignOrder(c.activeOrderNumber);
                } else {
                    courier.setAvailable(c.available);
                }
                couriers.put(courier.id().toUpperCase(), courier);
            }
        }
    }

    @Override
    public Courier findById(String courierId) {
        if (courierId == null) return null;
        return couriers.get(courierId.trim().toUpperCase());
    }

    @Override
    public List<Courier> findAll() {
        return new ArrayList<>(couriers.values());
    }

    @Override
    public void save(Courier courier) {
        couriers.put(courier.id().toUpperCase(), courier);
        flushToDisk();
    }

    private void flushToDisk() {
        FileDto dto = new FileDto();
        dto.couriers = new ArrayList<>();
        for (Courier c : couriers.values()) {
            CourierDto cd = new CourierDto();
            cd.id = c.id();
            cd.name = c.name();
            cd.email = c.email();
            cd.currentDistrict = c.currentDistrict();
            cd.available = c.isAvailable();
            cd.activeOrderNumber = c.activeOrderNumber();
            dto.couriers.add(cd);
        }
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Path tempFile = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(tempFile, StandardCharsets.UTF_8)) {
                gson.toJson(dto, writer);
            }
            Files.move(tempFile, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new DataLoadException("Cannot write courier data file: " + file, e);
        }
    }

    private static class FileDto {
        List<CourierDto> couriers;
    }

    private static class CourierDto {
        String id;
        String name;
        String email;
        String currentDistrict;
        boolean available;
        Integer activeOrderNumber;
    }
}
