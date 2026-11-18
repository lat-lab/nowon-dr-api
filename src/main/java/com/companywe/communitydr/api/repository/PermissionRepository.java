package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.Permission;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PermissionRepository extends JpaRepository<Permission, Long> {}
