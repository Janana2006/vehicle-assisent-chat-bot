package com.ai.boat.dto;

import com.ai.boat.entity.ConditionRating;

/** One line of an inspection checklist (used by the optional inspection-report drafting feature). */
public class ChecklistEntry {
    private final String section;
    private final String item;
    private final ConditionRating rating;
    private final String note;

    public ChecklistEntry(String section, String item, ConditionRating rating, String note) {
        this.section = section; this.item = item; this.rating = rating; this.note = note;
    }
    public String getSection() { return section; }
    public String getItem() { return item; }
    public ConditionRating getRating() { return rating; }
    public String getNote() { return note; }
}
