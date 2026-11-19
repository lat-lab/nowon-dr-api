package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.AlarmHistoryDetail;
import com.companywe.communitydr.api.domain.AlarmHistoryDetailPK;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlarmHistoryDetailRepository extends JpaRepository<AlarmHistoryDetail, AlarmHistoryDetailPK> {}
