package com.companywe.communitydr.api.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

/** 참여가 저장된 뒤 참여 완료 알림을 따로 돌려 보낸다. 알림이 실패해도 참여는 남는다 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CampaignJoinedListener {
    private final EventLifecycleService eventLifecycleService;

    public record CampaignJoined(Long eventId, UUID userUuid) {}

    @Async
    @TransactionalEventListener
    public void onJoined(CampaignJoined joined) {
        try {
            eventLifecycleService.notifyJoined(joined.eventId(), joined.userUuid());
        } catch (Exception e) {
            log.error("[event] {}차 참여 완료 알림 실패: {}", joined.eventId(), e.getMessage(), e);
        }
    }
}
