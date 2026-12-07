package com.ai.boat.repository;

import com.ai.boat.entity.MaintenanceGuide;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaintenanceGuideRepository extends JpaRepository<MaintenanceGuide, Long> {
    java.util.Optional<MaintenanceGuide> findBySlug(String slug);
}