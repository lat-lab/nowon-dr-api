package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.AlarmHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlarmHistoryRepository extends JpaRepository<AlarmHistory, Long> {

    boolean existsByEvent_EventIdAndAlarmTypeCode(Long eventId, String alarmTypeCode);
}
