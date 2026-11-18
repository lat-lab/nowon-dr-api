package com.companywe.communitydr.api.scheduler;

import com.companywe.communitydr.api.service.PowerAggregateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "cdr.scheduler", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PowerAggregateScheduler {
    private final PowerAggregateService powerAggregateService;

    /**
     * 15분 집계. 매분 10초에 확인하고, 끝난 구간 중 아직 집계하지 않은 것을 채운다.
     * (13:00~13:15 구간은 13:15:10 에 집계된다)
     */
    @Scheduled(cron = "10 * * * * *", zone = "Asia/Seoul")
    public void aggregate15min() {
        try {
            powerAggregateService.aggregate15min(LocalDateTime.now());
        } catch (Exception e) {
            log.error("[aggregate] 15분 집계 실패: {}", e.getMessage(), e);
        }
    }

    /** 일별 집계. 매일 00:05 에 어제까지 빠진 날을 채운다 (전날 마지막 15분 구간이 집계된 뒤) */
    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Seoul")
    public void aggregateDaily() {
        try {
            int days = powerAggregateService.aggregateDailyCatchUp(LocalDate.now());
            log.info("[aggregate] 일별 집계 {}일", days);
        } catch (Exception e) {
            log.error("[aggregate] 일별 집계 실패: {}", e.getMessage(), e);
        }
    }
}
