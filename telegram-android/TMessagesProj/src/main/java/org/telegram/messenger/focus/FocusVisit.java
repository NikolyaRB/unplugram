package org.telegram.messenger.focus;

/** One confirmed purpose, with the phone's offset captured at confirmation time. */
public final class FocusVisit {
    public final long id, timestamp;
    public final String purpose, zone;
    public final int offsetMinutes;
    public FocusVisit(long id, long timestamp, String purpose, String zone, int offsetMinutes) {
        this.id = id;
        this.timestamp = timestamp;
        this.purpose = FocusPurpose.checked(purpose);
        this.zone = zone;
        this.offsetMinutes = offsetMinutes;
    }
}
