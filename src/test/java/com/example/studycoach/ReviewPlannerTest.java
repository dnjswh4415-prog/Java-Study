package com.example.studycoach;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReviewPlannerTest {
    @Test
    void correctAnswersIncreaseTheIntervalWithAnUpperBound() {
        assertEquals(new ReviewPlanner.ReviewPlan(1, 2), ReviewPlanner.plan(true, 0));
        assertEquals(new ReviewPlanner.ReviewPlan(2, 5), ReviewPlanner.plan(true, 1));
        assertEquals(new ReviewPlanner.ReviewPlan(3, 14), ReviewPlanner.plan(true, 2));
        assertEquals(new ReviewPlanner.ReviewPlan(3, 14), ReviewPlanner.plan(true, 10));
    }

    @Test
    void wrongAnswerResetsStreakAndReturnsTomorrow() {
        assertEquals(new ReviewPlanner.ReviewPlan(0, 1), ReviewPlanner.plan(false, 3));
    }
}
