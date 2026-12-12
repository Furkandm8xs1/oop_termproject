package foodflow.domain.model;

import foodflow.domain.Texts;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Objects;

/** Daily opening-hours interval of a restaurant, supporting past-midnight shifts (BR-10). */
public final class OpeningHours {

    // GRASP Information Expert & SOLID SRP: owns openTime/closeTime and evaluates same-day and overnight ranges.
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final DayOfWeek dayOfWeek;
    private final LocalTime openTime;
    private final LocalTime closeTime;

    /** Creates a validated opening-hours interval for one day of the week. */
    public OpeningHours(DayOfWeek dayOfWeek, LocalTime openTime, LocalTime closeTime) {
        if (dayOfWeek == null) {
            throw new IllegalArgumentException("Day of week is required.");
        }
        if (openTime == null || closeTime == null) {
            throw new IllegalArgumentException("Open time and close time are required.");
        }
        if (openTime.equals(closeTime)) {
            throw new IllegalArgumentException("Open time and close time must not be identical.");
        }
        this.dayOfWeek = dayOfWeek;
        this.openTime = openTime;
        this.closeTime = closeTime;
    }

    /** Parses an "HH:MM-HH:MM" interval string for the given day of week. */
    public static OpeningHours parse(DayOfWeek dayOfWeek, String intervalText) {
        String cleaned = Texts.requireText(intervalText, "Opening hours interval");
        String[] parts = cleaned.split("-");
        if (parts.length != 2) {
            throw new IllegalArgumentException("Invalid opening hours format '" + intervalText + "' (expected HH:MM-HH:MM).");
        }
        try {
            LocalTime start = LocalTime.parse(parts[0].trim(), TIME_FORMAT);
            LocalTime end = LocalTime.parse(parts[1].trim(), TIME_FORMAT);
            return new OpeningHours(dayOfWeek, start, end);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid time in opening hours '" + intervalText + "'.", ex);
        }
    }

    /** Returns true when closeTime is earlier than openTime, meaning it runs past midnight (BR-10). */
    public boolean isOvernight() {
        return closeTime.isBefore(openTime);
    }

    /** Checks whether the restaurant is open at the given time on this entry's own calendar day (BR-10). */
    public boolean isOpenOnSameDay(LocalTime time) {
        if (time == null) {
            throw new IllegalArgumentException("Time is required.");
        }
        if (isOvernight()) {
            return !time.isBefore(openTime);
        }
        return !time.isBefore(openTime) && !time.isAfter(closeTime);
    }

    /** Checks whether an overnight shift from yesterday keeps the restaurant open early the next day (BR-10). */
    public boolean isOpenCarryOverNextDay(LocalTime time) {
        if (time == null) {
            throw new IllegalArgumentException("Time is required.");
        }
        return isOvernight() && !time.isAfter(closeTime);
    }

    /** Returns the day of week. */
    public DayOfWeek dayOfWeek() {
        return dayOfWeek;
    }

    /** Returns the opening time. */
    public LocalTime openTime() {
        return openTime;
    }

    /** Returns the closing time. */
    public LocalTime closeTime() {
        return closeTime;
    }

    /** Formats the interval as "HH:MM-HH:MM". */
    public String formatInterval() {
        return openTime.format(TIME_FORMAT) + "-" + closeTime.format(TIME_FORMAT);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof OpeningHours)) {
            return false;
        }
        OpeningHours other = (OpeningHours) obj;
        return dayOfWeek == other.dayOfWeek
                && openTime.equals(other.openTime)
                && closeTime.equals(other.closeTime);
    }

    @Override
    public int hashCode() {
        return Objects.hash(dayOfWeek, openTime, closeTime);
    }

    @Override
    public String toString() {
        return dayOfWeek + " " + formatInterval();
    }
}
