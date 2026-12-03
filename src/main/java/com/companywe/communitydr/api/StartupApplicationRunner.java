package com.companywe.communitydr.api;

import com.companywe.communitydr.api.service.HouseholdService;
import com.companywe.communitydr.api.service.MeterBackfillService;
import com.companywe.communitydr.api.service.MeterCollectService;
import com.companywe.communitydr.api.service.PowerAggregateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 기동할 때 한 번: 명단의 평문 전화번호 암호화, 계측기 등록과 빠진 계측값 보충, 꺼져 있던 동안 빠진 집계 채우기 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StartupApplicationRunner implements ApplicationRunner {

    private final HouseholdService householdService;
    private final MeterCollectService meterCollectService;
    private final MeterBackfillService meterBackfillService;
    private final PowerAggregateService powerAggregateService;

    @Value("${cdr.scheduler.enabled:true}")
    private boolean schedulerEnabled;

    @Override
    public void run(ApplicationArguments args) {
        householdService.encryptPlainMobileNumbers();

        if (schedulerEnabled) {
            // 계측 API 가 답하지 않아도 서버는 뜬다. 수집 스케줄러가 이어서 다시 시도한다
            try {
                meterCollectService.registerMeters();
                meterBackfillService.backfill(LocalDateTime.now());
            } catch (Exception e) {
                log.error("[meter] 기동 시 계측기 등록·보충 수집 실패: {}", e.getMessage(), e);
            }
            try {
                powerAggregateService.aggregate15min(LocalDateTime.now());
                powerAggregateService.aggregateDailyCatchUp(LocalDate.now());
            } catch (Exception e) {
                log.error("[meter] 기동 시 집계 보정 실패: {}", e.getMessage(), e);
            }
        }
    }
}
