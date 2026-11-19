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
    /** 이벤트 차수 */
    private Long eventId;
    private LocalDateTime startDateTime;
    private LocalDateTime endDateTime;
    /** 시작까지 남은 시간(예정), 종료까지 남은 시간(진행중) (분) */
    private Long minutesToStart;
    private Long minutesToEnd;
    /** 진행률 (%) */
    private Integer progressPercent;

    private Double targetReductionKw;
    private Integer unitPrice;
    /** 예정 정산금 (원) = 감축 목표량 × 캠페인 시간 × 단가 */
    private Integer expectedSettlementAmount;
    /** 기준부하 평균 (kW), 목표 수요전력 (kW) = 기준부하 − 감축 목표량 */
    private Double cblKw;
    private Double targetDemandKw;

    // ----- 진행중일 때 -----
    /** 감축현황: 지금 감축 중인 전력 (kW), 지금까지의 감축량 (kWh) */
    private Double currentReductionKw;
    private Double reductionKwh;
    /** 예상 정산 금액 (원) = 지금까지의 감축량 × 단가, 세대당 = ÷ 현재 참여자 수 */
    private Integer estimatedSettlementAmount;
    private Integer perHouseholdAmount;

    /** 참여자 수 (현재까지 참여하기를 누른 세대) */
    private Integer participantCount;

    // ----- 참여자 본인 -----
    private Boolean participated;
    private LocalDateTime participatedAt;
    /** 절전 실천 가이드와 체크 현황 (n / 3개) */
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
        private String householdName;
        private String dong;
        private String ho;
        private LocalDateTime participatedAt;
        /** 실천 확인 (체크한 항목 수) */
        private Integer checkedCount;
    }
}
