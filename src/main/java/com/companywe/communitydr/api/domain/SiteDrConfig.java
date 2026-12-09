package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** 건물별 DR 설정. 줄이 있는 건물만 DR 에 나온다. 크레딧 금액은 모두 원 */
@Entity
@Getter
@Table(name = "dr_place_config")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SiteDrConfig extends BaseTimeEntity {

    @Id
    @Column(name = "place_id")
    private UUID siteUuid;

    /** 감축량 계산과 전력 화면에 쓸 계측기 (dr_meter) */
    @Column(name = "meter_id")
    private Long meterId;

    /** 세대당 한 번 */
    @Column(name = "credit_signup", nullable = false)
    private Integer creditSignup;

    /** 세대당 한 번 */
    @Column(name = "credit_first", nullable = false)
    private Integer creditFirst;

    @Column(name = "credit_streak_3", nullable = false)
    private Integer creditStreak3;

    @Column(name = "credit_streak_6", nullable = false)
    private Integer creditStreak6;

    @Column(name = "credit_streak_9", nullable = false)
    private Integer creditStreak9;

    /** 연속 12회와 그 뒤 3회마다(15, 18 …) */
    @Column(name = "credit_streak_12", nullable = false)
    private Integer creditStreak12;

    /** 원/kWh. 단지 전체 감축량에 곱해 참여 세대가 똑같이 나눈다 */
    @Column(name = "credit_per_kwh", nullable = false)
    private Integer creditPerKwh;

    /** 목표를 달성한 회차의 참여 세대마다 */
    @Column(name = "credit_goal", nullable = false)
    private Integer creditGoal;

    /** 목표를 연속으로 달성한 2회째부터 참여 세대마다 추가 */
    @Column(name = "credit_goal_streak", nullable = false)
    private Integer creditGoalStreak;

    /** 적립한 크레딧 합의 한도. null 이면 한도가 없다 */
    @Column(name = "budget")
    private Long budgetCredit;

    /** 회원가입 + 첫 참여 크레딧 합의 한도. null 이면 한도가 없다 */
    @Column(name = "onetime_limit")
    private Long onetimeLimit;

    @Column(name = "facility_capacity_kw")
    private Double facilityCapacityKw;

    @Column(name = "base_power_kw")
    private Double basePowerKw;

    /** 기본요금 산정기준. 기존 서비스(ZEMS)의 값을 넣어 둔다 */
    @Column(name = "billing_basis_kw")
    private Double billingBasisKw;

    @Column(name = "sponsor_text", length = 200)
    private String sponsorText;

    @Column(name = "inquiry_name", length = 50)
    private String inquiryName;

    @Column(name = "inquiry_tel", length = 20)
    private String inquiryTel;

    @Column(name = "inquiry_email", length = 50)
    private String inquiryEmail;

    public void updateMeterId(Long meterId) {
        this.meterId = meterId;
    }
}
