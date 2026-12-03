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
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "cdr.scheduler", name = "enabled", havingValue = "true", matchIfMissing = true)
public class MeterCollectScheduler {
    private final MeterCollectService meterCollectService;
    private final MeterBackfillService meterBackfillService;

    private static final int REGISTER_RETRY_MINUTES = 10;
    private LocalDateTime lastRegisterTriedAt;

    /** 계측 API 는 5분마다 5개를 한꺼번에 올리므로 대부분의 실행은 빈 답을 받고, 5분에 한 번 5건을 받는다 */
    @Scheduled(initialDelayString = "5000", fixedDelayString = "${cdr.meter.collect-interval-ms:60000}")
    public void collect() {
        if (!meterCollectService.isEnabled()) return;
        LocalDateTime now = LocalDateTime.now();
        List<MeterDevice> devices = meterCollectService.findDevices();
        if (devices.isEmpty() && registerIfDue(now)) {
            devices = meterCollectService.findDevices();
        }
        for (MeterDevice device : devices) {
            try {
                int count = meterCollectService.collect(device, now);
                if (count > 5) log.info("[meter] {} 밀린 값 {}건을 받았습니다.", device.meterNo(), count);
            } catch (Exception e) {
                // 한 계측기가 실패해도 다른 계측기와 다음 실행은 계속한다
                log.error("[meter] {} 수집 실패: {}", device.meterNo(), e.getMessage(), e);
            }
        }
    }

    /** 등록된 계측기가 하나도 없으면 10분에 한 번 등록을 다시 해 본다. 새로 등록한 계측기가 있으면 true */
    private boolean registerIfDue(LocalDateTime now) {
        if (lastRegisterTriedAt != null && now.isBefore(lastRegisterTriedAt.plusMinutes(REGISTER_RETRY_MINUTES))) return false;
        lastRegisterTriedAt = now;
        try {
            return meterCollectService.registerMeters() > 0;
        } catch (Exception e) {
            log.error("[meter] 계측기 등록 실패: {}", e.getMessage(), e);
            return false;
        }
    }

    /** 02:00 정산 전에 빠진 1분 값을 다시 받는다. 평소 수집은 마지막으로 받은 시각 다음부터만 받으므로 그 앞의 빈 구간은 여기서 채운다 */
    @Scheduled(cron = "${cdr.meter.backfill-cron:0 30 1 * * *}", zone = "Asia/Seoul")
    public void backfill() {
        if (!meterCollectService.isEnabled()) return;
        try {
            meterCollectService.registerMeters();
        } catch (Exception e) {
            log.error("[meter] 계측기 등록 실패: {}", e.getMessage(), e);
        }
        try {
            meterBackfillService.backfill(LocalDateTime.now());
        } catch (Exception e) {
            log.error("[meter] 보충 수집 실패: {}", e.getMessage(), e);
        }
    }
}
