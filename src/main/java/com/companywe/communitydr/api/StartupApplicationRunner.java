package com.companywe.communitydr.api;

import com.companywe.communitydr.api.service.PartitionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 서버가 기동할 때 한 번 실행한다.
 * 서버가 꺼져 있어 월말 스케줄을 놓쳤더라도, 이번 달과 다음 달 파티션이 있도록 보장한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StartupApplicationRunner implements ApplicationRunner {
    private final PartitionService partitionService;

    @Override
    public void run(ApplicationArguments args) {
        LocalDate today = LocalDate.now();
        partitionService.createMonthPartitions(today);
        partitionService.createMonthPartitions(today.plusMonths(1));
    }
}
