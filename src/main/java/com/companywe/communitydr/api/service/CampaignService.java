package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.DrEventParticipation;
import com.companywe.communitydr.api.domain.DrEventParticipationGuide;
import com.companywe.communitydr.api.domain.DrEventParticipationGuidePK;
import com.companywe.communitydr.api.domain.DrGuide;
import com.companywe.communitydr.api.domain.Section;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.EventException;
import com.companywe.communitydr.api.repository.DrEventParticipationGuideRepository;
import com.companywe.communitydr.api.repository.DrEventParticipationRepository;
import com.companywe.communitydr.api.repository.DrEventRepository;
import com.companywe.communitydr.api.repository.DrGuideRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** 참여자의 절전 캠페인 참여와 실천 체크. 참여는 세대 단위라 한 세대에서 한 명만 참여된다 */
@Service
@RequiredArgsConstructor
public class CampaignService {
    private static final List<String> JOINABLE_STATUS = List.of(CommCd.EvtStat.PLANNED, CommCd.EvtStat.RUNNING);

    private final DrEventRepository drEventRepository;
    private final DrEventParticipationRepository drEventParticipationRepository;
    private final DrEventParticipationGuideRepository drEventParticipationGuideRepository;
    private final DrGuideRepository drGuideRepository;
    private final LoginUserService loginUserService;
    private final SettlementService settlementService;
    private final ApplicationEventPublisher eventPublisher;

    /** 예정 알림 시각(시작 1시간 전)부터 참여 마감(캠페인 시간의 절반)까지 누를 수 있다. 참여할 때의 예상 크레딧을 함께 남긴다 */
    @Transactional
    public void participate(Long eventId) {
        Users user = loginUserService.getUser();
        Section section = loginUserService.getSection(user);
        DrEvent event = getMyEvent(eventId, user);

        LocalDateTime now = LocalDateTime.now();
        if (!JOINABLE_STATUS.contains(event.getEventStatusCode()) || !event.isJoinableAt(now)) {
            throw new EventException(ErrorCode.EVENT_NOT_JOINABLE);
        }
        drEventParticipationRepository.findByEvent_EventIdAndSection_SectionUuid(eventId, section.getSectionUuid())
                .ifPresent(participation -> {
                    throw alreadyParticipated(participation, user.getUserUuid());
                });

        DrEventParticipation participation = DrEventParticipation.builder()
                .event(event)
                .section(section)
                .user(user)
                .participationDateTime(now)
                .build();
        participation.updateEstimatedCredit(settlementService.estimateParticipationCredit(event, section));
        try {
            drEventParticipationRepository.saveAndFlush(participation);
        } catch (DataIntegrityViolationException e) {
            // 같은 세대에서 거의 동시에 눌렀다: 먼저 들어온 요청이 이미 저장했다
            throw new EventException(ErrorCode.HOUSEHOLD_ALREADY_PARTICIPATED);
        }
        if (Boolean.TRUE.equals(user.getNotiUseFlag())) {
            eventPublisher.publishEvent(new CampaignJoinedListener.CampaignJoined(eventId, user.getUserUuid()));
        }
    }

    /** 진행 중인 캠페인에 참여하기를 누른 사람만 할 수 있다. 본인 확인용이며 정산에는 영향이 없다 */
    @Transactional
    public void checkGuide(Long eventId, Long guideId, boolean checked) {
        Users user = loginUserService.getUser();
        Section section = loginUserService.getSection(user);
        DrEvent event = getMyEvent(eventId, user);
        DrEventParticipation participation = drEventParticipationRepository
                .findByEvent_EventIdAndSection_SectionUuid(eventId, section.getSectionUuid())
                .filter(p -> p.getUser().getUserUuid().equals(user.getUserUuid()))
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

    private DrEvent getMyEvent(Long eventId, Users user) {
        UUID siteUuid = user.getSite() == null ? null : user.getSite().getSiteUuid();
        return drEventRepository.findById(eventId)
                .filter(e -> e.getSite().getSiteUuid().equals(siteUuid))
                .orElseThrow(() -> new EventException(ErrorCode.NOT_FOUND_EVENT));
    }

    private static EventException alreadyParticipated(DrEventParticipation participation, UUID userUuid) {
        return new EventException(participation.getUser().getUserUuid().equals(userUuid)
                ? ErrorCode.ALREADY_PARTICIPATED
                : ErrorCode.HOUSEHOLD_ALREADY_PARTICIPATED);
    }
}
