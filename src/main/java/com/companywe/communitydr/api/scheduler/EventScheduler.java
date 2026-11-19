package com.companywe.communitydr.api.scheduler;

import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.service.EventLifecycleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "cdr.scheduler", name = "enabled", havingValue = "true", matchIfMissing = true)
public class EventScheduler {
    private final EventLifecycleService eventLifecycleService;

    /**
     * 캠페인 상태 전환. 매분 2초에 확인한다 (13:00 시작이면 13:00:02 에 "진행"이 된다).
     * 서버가 꺼져 있다가 켜져도, 시각이 지난 캠페인은 켜진 뒤 첫 실행에서 한꺼번에 처리된다.
     */
    @Scheduled(cron = "2 * * * * *", zone = "Asia/Seoul")
    public void run() {
        LocalDateTime now = LocalDateTime.now();
        for (DrEvent event : eventLifecycleService.findToStart(now)) {
            safely("시작", event, () -> eventLifecycleService.start(event.getEventId()));
        }
        for (DrEvent event : eventLifecycleService.findToEnd(now)) {
            safely("종료", event, () -> eventLifecycleService.end(event.getEventId()));
        }
        for (DrEvent event : eventLifecycleService.findToSettle(now)) {
            safely("정산", event, () -> eventLifecycleService.settle(event.getEventId()));
        }
    }

    // 한 캠페인이 실패해도 다른 캠페인과 다음 실행은 계속한다
    private void safely(String step, DrEvent event, Runnable action) {
        try {
            action.run();
        } catch (Exception e) {
            log.error("[event] {}차 {} 실패: {}", event.getEventId(), step, e.getMessage(), e);
        }
    }
}
