package com.companywe.communitydr.api.scheduler;

import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.service.SettlementService;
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
public class SettlementScheduler {
    private final SettlementService settlementService;

    /** 캠페인이 끝난 다음 날 02:00, 빠진 1분 값 보충(01:30) 뒤에 정산한다. 놓쳤거나 계측값이 모자라 미룬 캠페인은 다음 실행에서 함께 정산된다 */
    @Scheduled(cron = "${cdr.settle-cron:0 0 2 * * *}", zone = "Asia/Seoul")
    public void settle() {
        LocalDate today = LocalDate.now();
        for (DrEvent event : settlementService.findToSettle(today)) {
            try {
                settlementService.settle(event.getEventId(), today);
            } catch (Exception e) {
                // 한 캠페인이 실패해도 다른 캠페인과 다음 실행은 계속한다
                log.error("[event] {}차 정산 실패: {}", event.getEventId(), e.getMessage(), e);
            }
        }
    }
}
