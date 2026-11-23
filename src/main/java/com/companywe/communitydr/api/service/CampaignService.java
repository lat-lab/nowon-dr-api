package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.DrEventParticipation;
import com.companywe.communitydr.api.domain.DrEventParticipationGuide;
import com.companywe.communitydr.api.domain.DrEventParticipationGuidePK;
import com.companywe.communitydr.api.domain.DrGuide;
import com.companywe.communitydr.api.domain.Household;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.EventException;
import com.companywe.communitydr.api.repository.DrEventParticipationGuideRepository;
import com.companywe.communitydr.api.repository.DrEventParticipationRepository;
import com.companywe.communitydr.api.repository.DrEventRepository;
import com.companywe.communitydr.api.repository.DrGuideRepository;
import com.companywe.communitydr.api.repository.HouseholdRepository;
import com.companywe.communitydr.api.util.AuthenticationUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/** 참여자의 절전 캠페인 참여와 실천 체크 */
@Service
@RequiredArgsConstructor
public class CampaignService {
    private final DrEventRepository drEventRepository;
    private final DrEventParticipationRepository drEventParticipationRepository;
    private final DrEventParticipationGuideRepository drEventParticipationGuideRepository;
    private final DrGuideRepository drGuideRepository;
    private final HouseholdRepository householdRepository;

    /**
     * 절전 캠페인 참여하기. 예정 상태부터 종료 전까지 누를 수 있고, 한 번만 누를 수 있다.
     * 진행 중에 참여해도 처음부터 참여한 세대와 똑같이 나눈다.
     */
    @Transactional
    public void participate(Long eventId) {
        UUID userUuid = AuthenticationUtil.getUserUuid();
        Household household = householdRepository.findByUser_UserUuid(userUuid)
                .orElseThrow(() -> new EventException(ErrorCode.NOT_FOUND_HOUSEHOLD));
        DrEvent event = drEventRepository.findById(eventId)
                .filter(e -> e.getSite().getSiteUuid().equals(household.getSite().getSiteUuid()))
                .orElseThrow(() -> new EventException(ErrorCode.NOT_FOUND_EVENT));

        LocalDateTime now = LocalDateTime.now();
        boolean joinable = (CommCd.EvtStat.PLANNED.equals(event.getEventStatusCode())
                || CommCd.EvtStat.RUNNING.equals(event.getEventStatusCode()))
                && now.isBefore(event.getEventEndDateTime());
        if (!joinable) {
            throw new EventException(ErrorCode.EVENT_NOT_JOINABLE);
        }
        if (drEventParticipationRepository.existsByEvent_EventIdAndUser_UserUuid(eventId, userUuid)) {
            throw new EventException(ErrorCode.ALREADY_PARTICIPATED);
        }

        try {
            drEventParticipationRepository.saveAndFlush(DrEventParticipation.builder()
                    .event(event)
                    .user(household.getUser())
                    .household(household)
                    .participationDateTime(now)
                    .build());
        } catch (DataIntegrityViolationException e) {
            // 참여하기를 거의 동시에 두 번 누른 경우: 먼저 들어온 요청이 이미 저장했다
            throw new EventException(ErrorCode.ALREADY_PARTICIPATED);
        }
    }

    /** 절전 실천 가이드 체크. 진행 중인 캠페인에 참여한 사람만 할 수 있다. 본인 확인용이며 정산에는 영향이 없다 */
    @Transactional
    public void checkGuide(Long eventId, Long guideId, boolean checked) {
        UUID userUuid = AuthenticationUtil.getUserUuid();
        DrEvent event = drEventRepository.findById(eventId)
                .orElseThrow(() -> new EventException(ErrorCode.NOT_FOUND_EVENT));
        DrEventParticipation participation = drEventParticipationRepository
                .findByEvent_EventIdAndUser_UserUuid(eventId, userUuid)
                .orElseThrow(() -> new EventException(ErrorCode.NOT_PARTICIPATED));
        if (!CommCd.EvtStat.RUNNING.equals(event.getEventStatusCode())) {
            throw new EventException(ErrorCode.EVENT_NOT_RUNNING);
        }
        DrGuide guide = drGuideRepository.findById(guideId)
                .filter(g -> Boolean.TRUE.equals(g.getUseFlag()))
                .orElseThrow(() -> new EventException(ErrorCode.NOT_FOUND_GUIDE));

        DrEventParticipationGuidePK id = new DrEventParticipationGuidePK(participation.getParticipationId(), guide.getGuideId());
        boolean exists = drEventParticipationGuideRepository.existsById(id);
        if (checked && !exists) {
            drEventParticipationGuideRepository.save(
                    new DrEventParticipationGuide(participation.getParticipationId(), guide.getGuideId()));
        } else if (!checked && exists) {
            drEventParticipationGuideRepository.deleteById(id);
        }
    }
}
