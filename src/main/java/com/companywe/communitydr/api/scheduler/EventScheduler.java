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
     * 예정 알림과 캠페인 상태 전환. 서버가 꺼져 있다가 켜지면 시각이 지난 캠페인은 첫 실행에서 한꺼번에 처리되고,
     * 그때 종료 시각까지 지난 캠페인은 시작 알림 없이 종료 알림만 나간다.
     */
    @Scheduled(cron = "2 * * * * *", zone = "Asia/Seoul")
    public void run() {
        LocalDateTime now = LocalDateTime.now();
        for (DrEvent event : eventLifecycleService.findToNotify(now)) {
            safely("예정 알림", event, () -> eventLifecycleService.notifyPlanned(event.getEventId()));
        }
        for (DrEvent event : eventLifecycleService.findToStart(now)) {
            safely("시작", event, () -> eventLifecycleService.start(event.getEventId(), now));
        }
        for (DrEvent event : eventLifecycleService.findToEnd(now)) {
            safely("종료", event, () -> eventLifecycleService.end(event.getEventId()));
        }
        for (DrEvent event : eventLifecycleService.findToNotifyEnd(now)) {
            safely("종료 알림", event, () -> eventLifecycleService.notifyEnded(event.getEventId(), now));
        }
        for (DrEvent event : eventLifecycleService.findToFillBaseline()) {
            safely("기준값 계산", event, () -> eventLifecycleService.fillBaseline(event.getEventId(), now));
        }
        for (DrEvent event : eventLifecycleService.findToUrge(now)) {
            safely("감축 독려", event, () -> eventLifecycleService.urge(event.getEventId(), now));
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
