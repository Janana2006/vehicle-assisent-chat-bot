package com.ai.boat.service;

import com.ai.boat.dto.AiModels.ReportScore;
import com.ai.boat.dto.ChecklistEntry;
import com.ai.boat.entity.ConditionRating;
import com.ai.boat.entity.OverallCondition;

import java.util.List;

/**
 * Deterministic condition score calculated from the checklist (NOT by the AI model),
 * so the same checklist always gives the same score. GOOD = 100, FAIR = 60, POOR = 0.
 * If any item needs repair (POOR), the suggested overall condition is at most GOOD.
 * The inspector can still choose a different overall condition before publishing.
 */
public final class ReportScoring {

    private ReportScoring() {
    }

    public static ReportScore score(List<ChecklistEntry> checklist) {
        int good = 0, fair = 0, poor = 0;
        for (ChecklistEntry e : checklist) {
            if (e.getRating() == ConditionRating.GOOD) good++;
            else if (e.getRating() == ConditionRating.FAIR) fair++;
            else if (e.getRating() == ConditionRating.POOR) poor++;
        }
        int checked = good + fair + poor;
        if (checked == 0) {
            return new ReportScore(0, null, 0, 0, 0, 0);
        }
        int score = Math.round((good * 100f + fair * 60f) / checked);
        OverallCondition condition;
        if (score >= 85) condition = OverallCondition.EXCELLENT;
        else if (score >= 70) condition = OverallCondition.GOOD;
        else if (score >= 50) condition = OverallCondition.FAIR;
        else condition = OverallCondition.POOR;
        if (poor > 0 && condition == OverallCondition.EXCELLENT) {
            condition = OverallCondition.GOOD;
        }
        return new ReportScore(score, condition, good, fair, poor, checked);
    }
}
