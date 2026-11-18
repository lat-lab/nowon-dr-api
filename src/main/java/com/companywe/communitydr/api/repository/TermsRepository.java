package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.Terms;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TermsRepository extends JpaRepository<Terms, Long> {
    List<Terms> findAllByOrderByTermsIdAsc();
}
