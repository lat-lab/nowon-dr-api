package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.ProgressiveRate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface ProgressiveRateRepository extends JpaRepository<ProgressiveRate, Long> {
    List<ProgressiveRate> findAllBySeasonCodeAndApplyStartDateLessThanEqualOrderByTierNoAscApplyStartDateDesc(
            String seasonCode, LocalDate date);
}
