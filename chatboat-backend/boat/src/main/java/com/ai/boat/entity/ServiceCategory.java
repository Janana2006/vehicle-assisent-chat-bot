package com.ai.boat.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "service_categories")
public class ServiceCategory extends BaseEntity {
    @Column(nullable = false, unique = true, length = 80)
    private String slug;
    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 120) private String nameSi;
    @Column(length = 120) private String nameTa;

    public String nameIn(String lang) {
        String v = "si".equals(lang) ? nameSi : "ta".equals(lang) ? nameTa : name;
        return v == null || v.isBlank() ? name : v;
    }
    public void setNameSi(String v) { this.nameSi = v; }
    public void setNameTa(String v) { this.nameTa = v; }

    public ServiceCategory() {}
    public ServiceCategory(String slug, String name) { this.slug = slug; this.name = name; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}