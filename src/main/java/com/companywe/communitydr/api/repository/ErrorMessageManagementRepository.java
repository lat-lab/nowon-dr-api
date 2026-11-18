package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.ErrorMessageManagement;
import com.companywe.communitydr.api.domain.ErrorMessageManagementPK;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ErrorMessageManagementRepository extends JpaRepository<ErrorMessageManagement, ErrorMessageManagementPK> {
    List<ErrorMessageManagement> findAllByName(String name);
}
