package _thYearProjectManagamentSystemGroup20.Availability;

import _thYearProjectManagamentSystemGroup20.model.Project;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.util.List;
import java.util.stream.IntStream;

@Service
public class AvailabilityService {
    public static final List<DayOfWeek> DAYS = List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY);
    public static final List<Integer> HOURS = IntStream.range(9, 16).boxed().toList();

    private final AvailabilityRepo repository;

    public AvailabilityService(AvailabilityRepo repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<String> getAvailability(String username) {
        return slotNames(repository.findAllByUsernameAndProjectIsNull(username));
    }

    @Transactional(readOnly = true)
    public List<String> getAvailability(String username, Project project, boolean professor) {
        return slotNames(repository.findAllByUsernameAndProjectAndProfessor(username, project, professor));
    }

    private List<String> slotNames(List<Availability> availability) {
        return availability.stream()
                .map(slot -> slot.getDayOfWeek().name() + "_" + slot.getStartHour())
                .toList();
    }

    @Transactional
    public void saveAvailability(String username, List<String> slots) {
        List<Availability> availability = parseSlots(username, slots);
        repository.deleteAllByUsernameAndProjectIsNull(username);
        repository.saveAll(availability);
    }

    @Transactional
    public void saveAvailability(String username, Project project, boolean professor, List<String> slots) {
        List<Availability> availability = parseSlots(username, slots);
        availability.forEach(slot -> slot.assignProject(project, professor));
        repository.deleteAllByUsernameAndProjectAndProfessor(username, project, professor);
        repository.saveAll(availability);
    }

    private List<Availability> parseSlots(String username, List<String> slots) {
        // Validate every slot before replacing the user's existing selection.
        return slots.stream().distinct().map(slot -> {
            if (slot == null || !slot.matches("(MONDAY|TUESDAY|WEDNESDAY|THURSDAY|FRIDAY)_(9|1[0-5])")) {
                throw new IllegalArgumentException("Invalid availability slot: " + slot);
            }
            String[] parts = slot.split("_");
            return Availability.createAvailability(username, DayOfWeek.valueOf(parts[0]),
                    Integer.parseInt(parts[1]));
        }).toList();
    }
}
