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

    /** 아직 집계하지 않은 구간을 채운다. 15분 수요전력은 5분 값 3개가 모두 들어온 뒤에 생긴다 (13:00~13:15 구간은 13:16:10 무렵) */
    @Scheduled(cron = "10 * * * * *", zone = "Asia/Seoul")
    public void aggregate15min() {
        try {
            powerAggregateService.aggregate15min(LocalDateTime.now());
        } catch (Exception e) {
            log.error("[aggregate] 5분·15분 집계 실패: {}", e.getMessage(), e);
        }
    }

    /** 지난 며칠의 일·월 피크를 다시 계산한다 (늦게 채워진 값 반영) */
    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Seoul")
    public void aggregateDaily() {
        try {
            int days = powerAggregateService.aggregateDailyCatchUp(LocalDate.now());
            log.info("[aggregate] 피크 보정 {}일", days);
        } catch (Exception e) {
            log.error("[aggregate] 피크 보정 실패: {}", e.getMessage(), e);
        }
    }
}
