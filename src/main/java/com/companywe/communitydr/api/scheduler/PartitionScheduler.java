package com.companywe.communitydr.api.scheduler;

import com.companywe.communitydr.api.service.PartitionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "cdr.scheduler", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PartitionScheduler {
    private final PartitionService partitionService;

    /** 매달 마지막 날 01:00 (한국 시간)에 다음 달 파티션을 만든다. */
    @Scheduled(cron = "0 0 1 L * *", zone = "Asia/Seoul")
    public void createNextMonthPartitions() {
        partitionService.createMonthPartitions(LocalDate.now().plusMonths(1));
    }
}
