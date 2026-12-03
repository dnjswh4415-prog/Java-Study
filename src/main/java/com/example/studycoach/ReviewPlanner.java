package com.example.studycoach;

/** A small, deterministic review cadence. Not an ML model. */
public final class ReviewPlanner {
    private ReviewPlanner() {}

    public static ReviewPlan plan(boolean correct, int previousStreak) {
        if (!correct) return new ReviewPlan(0, 1);
        int streak = Math.min(Math.max(previousStreak, 0) + 1, 3);
        int intervalDays = switch (streak) {
            case 1 -> 2;
            case 2 -> 5;
            default -> 14;
        };
        return new ReviewPlan(streak, intervalDays);
    }

    public record ReviewPlan(int streak, int intervalDays) {}
}
