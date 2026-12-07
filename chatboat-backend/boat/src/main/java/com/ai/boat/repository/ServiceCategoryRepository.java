package com.ai.boat.repository;

import com.ai.boat.entity.ServiceCategory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceCategoryRepository extends JpaRepository<ServiceCategory, Long> {
    java.util.Optional<ServiceCategory> findBySlug(String slug);
}