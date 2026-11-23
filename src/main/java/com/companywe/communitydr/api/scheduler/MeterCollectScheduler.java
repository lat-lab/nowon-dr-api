package com.companywe.communitydr.api.scheduler;

import com.companywe.communitydr.api.meter.MeterDevice;
import com.companywe.communitydr.api.service.MeterBackfillService;
import com.companywe.communitydr.api.service.MeterCollectService;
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
public class MeterCollectScheduler {
    private final MeterCollectService meterCollectService;
    private final MeterBackfillService meterBackfillService;

    /** 계측값 수집 + 정제. 앞 실행이 끝나고 설정한 주기(기본 1분) 뒤에 다시 돈다 */
    @Scheduled(initialDelayString = "5000", fixedDelayString = "${cdr.meter.collect-interval-ms:60000}")
    public void collect() {
        LocalDateTime now = LocalDateTime.now();
        for (MeterDevice device : meterCollectService.findDevices()) {
            try {
                int count = meterCollectService.collect(device, now);
                if (count > 5) log.info("[meter] {} 밀린 값 {}건을 받았습니다.", device.deviceId(), count);
            } catch (Exception e) {
                // 한 장치가 실패해도 다른 장치와 다음 실행은 계속한다
                log.error("[meter] {} 수집 실패: {}", device.deviceId(), e.getMessage(), e);
            }
        }
    }

    /**
     * 보충 수집. 매일 03:30 에 최근 며칠의 1분값에서 빠진 분을 찾아 다시 받는다.
     * (평소 수집은 마지막으로 받은 시각 다음부터만 받으므로, 그 앞에 생긴 빈 구간은 여기서 채운다)
     */
    @Scheduled(cron = "${cdr.meter.backfill-cron:0 30 3 * * *}", zone = "Asia/Seoul")
    public void backfill() {
        try {
            meterBackfillService.backfill(LocalDateTime.now());
        } catch (Exception e) {
            log.error("[meter] 보충 수집 실패: {}", e.getMessage(), e);
        }
    }
}
