package dev.moono.unloadedactivity.api;

import org.jetbrains.annotations.Nullable;

import java.util.List;

public record OccurrencesAndTimings(int occurrences, List<Long> remainingTicks, long endDayTick, long endGameTick, long endMs) {
    public static OccurrencesAndTimings empty(SimulatedTime simulatedTime) {
        return OccurrencesAndTimings.fastDuration(0, simulatedTime);
    }

    public static OccurrencesAndTimings fastDuration(int occurrences, SimulatedTime simulatedTime) {
        return new OccurrencesAndTimings(
                occurrences,
                List.of(simulatedTime.remainingTicks()),
                simulatedTime.endDayTick(),
                simulatedTime.endGameTick(),
                simulatedTime.endMs()
        );
    }

    public SimulatedTime getTimeAtOccurrence(int occurrence) {
        return new SimulatedTime(getRemainingTicksAtOccurrence(occurrence), endDayTick, endGameTick, endMs);
    }


    public long getRemainingTicksAtOccurrence(int occurrence) {
        if (occurrence >= remainingTicks.size()) {
            if (occurrence >= occurrences) return 0;
            int missingOccurrences = occurrences - remainingTicks.size();
            int whichMissingOccurrenceToUse = occurrence - remainingTicks.size();
            long lastRemainingTime = remainingTicks.get(remainingTicks.size() - 1);
            long occurrenceSize = lastRemainingTime / (missingOccurrences + 1);
            long multiply = missingOccurrences - whichMissingOccurrenceToUse;

            return occurrenceSize * multiply;
        }

        return remainingTicks.get(Math.max(0, occurrence));
    }

    public long getTickDurationForOccurrence(int occurrence) {
        return getRemainingTicksAtOccurrence(occurrence - 1) - getRemainingTicksAtOccurrence(occurrence);
    }

    public SimulatedTime getFinalTime() {
        return getTimeAtOccurrence(occurrences);
    }
}
