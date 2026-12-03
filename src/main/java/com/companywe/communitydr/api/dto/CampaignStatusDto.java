package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

/** 메인 화면의 절전 캠페인 상태 */
@Getter
@Builder
@AllArgsConstructor
public class CampaignStatusDto {
    /** NONE 예정된 캠페인 없음 / PLANNED 예정 / RUNNING 진행중 */
    private String state;
    private Long eventId;
    private LocalDateTime startDateTime;
    private LocalDateTime endDateTime;
    /** 예정 알림 시각. 여기부터 참여 마감 전까지 참여할 수 있다 */
    private LocalDateTime joinOpenDateTime;
    private LocalDateTime joinCloseDateTime;
    private Boolean joinable;
    private Long minutesToStart;
    private Long minutesToEnd;
    private Integer progressPercent;

    private Double targetReductionKw;
    /** 시작하고 몇 분 뒤에 채워진다. 목표 수요전력 = 기준값 − 목표 감축량 */
    private Double baselineKw;
    private Double targetDemandKw;

    // ----- 진행중일 때 -----
    /** 기준값 − 가장 최근 1분 값 (0 미만은 0) */
    private Double currentReductionKw;
    /** 기준값 − 시작부터 지금까지의 5분 값 평균 (0 미만은 0). 정산과 같은 방식 */
    private Double reductionKw;
    private Boolean goalReached;

    /** 참여 세대 수 */
    private Integer participantCount;

    // ----- 참여자 본인 -----
    /** 우리 세대가 참여했는지 (누가 눌렀든) */
    private Boolean participated;
    /** 실천 체크는 누른 사람만 할 수 있다 */
    private Boolean participatedByMe;
    private String participantName;
    private LocalDateTime participatedAt;
    /** 참여만으로 받는 예상 크레딧 (원) = 첫 참여 + 연속 참여. 감축 성과금·목표 달성금은 정산 때 정해져 넣지 않는다 */
    private Integer expectedCredit;
    private List<GuideDto> guides;
    private Integer checkedCount;
    private Integer guideCount;

    // ----- 운영자: 참여중인 세대 리스트 -----
    private List<ParticipantDto> participants;

    @Getter
    @AllArgsConstructor
    public static class GuideDto {
        private Long guideId;
        private String guideName;
        private String guideDesc;
        private Boolean checked;
    }

    @Getter
    @AllArgsConstructor
    public static class ParticipantDto {
        private String userName;
        private String dong;
        private String ho;
        private LocalDateTime participatedAt;
        private Integer checkedCount;
    }
}
