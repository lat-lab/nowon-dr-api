package com.companywe.communitydr.api;

import com.companywe.communitydr.api.service.HouseholdService;
import com.companywe.communitydr.api.service.MeterBackfillService;
import com.companywe.communitydr.api.service.PartitionService;
import com.companywe.communitydr.api.service.PowerAggregateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 서버가 기동할 때 한 번 실행한다.
 * - 서버가 꺼져 있어 월말 스케줄을 놓쳤더라도, 이번 달과 다음 달 파티션이 있도록 보장한다.
 * - 거주자 명단에 평문으로 들어 있는 전화번호를 암호화한다.
 * - 최근 며칠의 계측값에서 빠진 구간을 다시 받고, 꺼져 있던 동안 빠진 15분·일별 집계를 채운다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StartupApplicationRunner implements ApplicationRunner {
    private final PartitionService partitionService;
    private final HouseholdService householdService;
    private final PowerAggregateService powerAggregateService;
    private final MeterBackfillService meterBackfillService;

    @Value("${cdr.scheduler.enabled:true}")
    private boolean schedulerEnabled;

    @Override
    public void run(ApplicationArguments args) {
        LocalDate today = LocalDate.now();
        partitionService.createMonthPartitions(today);
        partitionService.createMonthPartitions(today.plusMonths(1));

        // SQL 로 넣은 거주자 명단의 전화번호를 암호화한다
        householdService.encryptPlainMobileNumbers();

        // 서버가 꺼져 있던 동안 빠진 집계를 채운다 (계측값 자체는 수집 스케줄러가 이어서 받는다)
        if (schedulerEnabled) {
            // 꺼져 있기 전에 빠진 계측값이 있었으면 새벽 보충 수집을 기다리지 않고 지금 한 번 채운다
            try {
                meterBackfillService.backfill(LocalDateTime.now());
            } catch (Exception e) {
                log.error("[meter] 기동 시 보충 수집 실패: {}", e.getMessage(), e);
            }
            powerAggregateService.aggregate15min(LocalDateTime.now());
            powerAggregateService.aggregateDailyCatchUp(today);
        }
    }
}
