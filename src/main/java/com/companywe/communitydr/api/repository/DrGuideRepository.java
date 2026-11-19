package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.DrGuide;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DrGuideRepository extends JpaRepository<DrGuide, Long> {
    List<DrGuide> findAllByUseFlagTrueOrderBySortIndexAsc();
}
