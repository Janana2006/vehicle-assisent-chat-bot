package com.ai.boat.entity;

import jakarta.persistence.*;

/** One entry of the knowledge base the chatbot (and its trained model) learns from. */
@Entity
@Table(name = "maintenance_guides")
public class MaintenanceGuide extends BaseEntity {
    @Column(nullable = false, unique = true, length = 80)
    private String slug;
    @Column(nullable = false, length = 120)
    private String title;
    @Column(length = 500)
    private String summary;
    /** Comma-separated symptom phrases (English / Singlish). Used for matching AND for training the model. */
    @Column(length = 1500)
    private String symptoms;
    /** One cause per line. */
    @Column(length = 1500)
    private String possibleCauses;
    /** One action per line. */
    @Column(length = 1500)
    private String recommendedActions;
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Urgency urgency;
    private Integer costMinLkr;
    private Integer costMaxLkr;
    @Column(length = 80)
    private String relatedCategorySlug;

    // ---- Sinhala / Tamil versions of the answer (English fields above are the fallback) ----
    @Column(length = 160) private String titleSi;
    @Column(length = 160) private String titleTa;
    @Column(length = 600) private String summarySi;
    @Column(length = 600) private String summaryTa;
    @Column(length = 1500) private String possibleCausesSi;
    @Column(length = 1500) private String possibleCausesTa;
    @Column(length = 1500) private String recommendedActionsSi;
    @Column(length = 1500) private String recommendedActionsTa;

    private static String pick(String lang, String en, String si, String ta) {
        String v = "si".equals(lang) ? si : "ta".equals(lang) ? ta : en;
        return v == null || v.isBlank() ? en : v;
    }
    public String titleIn(String lang) { return pick(lang, title, titleSi, titleTa); }
    public String summaryIn(String lang) { return pick(lang, summary, summarySi, summaryTa); }
    public String causesIn(String lang) { return pick(lang, possibleCauses, possibleCausesSi, possibleCausesTa); }
    public String actionsIn(String lang) { return pick(lang, recommendedActions, recommendedActionsSi, recommendedActionsTa); }
    public void setTitleSi(String v) { this.titleSi = v; }
    public void setTitleTa(String v) { this.titleTa = v; }
    public void setSummarySi(String v) { this.summarySi = v; }
    public void setSummaryTa(String v) { this.summaryTa = v; }
    public void setPossibleCausesSi(String v) { this.possibleCausesSi = v; }
    public void setPossibleCausesTa(String v) { this.possibleCausesTa = v; }
    public void setRecommendedActionsSi(String v) { this.recommendedActionsSi = v; }
    public void setRecommendedActionsTa(String v) { this.recommendedActionsTa = v; }

    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getSymptoms() { return symptoms; }
    public void setSymptoms(String symptoms) { this.symptoms = symptoms; }
    public String getPossibleCauses() { return possibleCauses; }
    public void setPossibleCauses(String possibleCauses) { this.possibleCauses = possibleCauses; }
    public String getRecommendedActions() { return recommendedActions; }
    public void setRecommendedActions(String recommendedActions) { this.recommendedActions = recommendedActions; }
    public Urgency getUrgency() { return urgency; }
    public void setUrgency(Urgency urgency) { this.urgency = urgency; }
    public Integer getCostMinLkr() { return costMinLkr; }
    public void setCostMinLkr(Integer costMinLkr) { this.costMinLkr = costMinLkr; }
    public Integer getCostMaxLkr() { return costMaxLkr; }
    public void setCostMaxLkr(Integer costMaxLkr) { this.costMaxLkr = costMaxLkr; }
    public String getRelatedCategorySlug() { return relatedCategorySlug; }
    public void setRelatedCategorySlug(String relatedCategorySlug) { this.relatedCategorySlug = relatedCategorySlug; }
}