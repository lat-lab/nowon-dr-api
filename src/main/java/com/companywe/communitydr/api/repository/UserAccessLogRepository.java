package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.UserAccessLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccessLogRepository extends JpaRepository<UserAccessLog, Long> {}
