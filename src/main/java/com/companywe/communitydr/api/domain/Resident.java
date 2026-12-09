package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 사전 등록 명단 (사람 단위). 가입할 때 이름·생년월일·동·호가 맞는 줄이 있으면 바로 승인된다 */
@Entity
@Getter
@Table(name = "dr_resident")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Resident extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long residentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id", nullable = false)
    private Section section;

    @Column(name = "name", length = 20, nullable = false)
    private String residentName;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    /** 암호화 저장. 가입 대조에는 쓰지 않는다 */
    @Column(name = "phone", length = 100)
    private String mobileNumber;

    /** 정보제공 동의일 */
    @Column(name = "consent_at")
    private LocalDateTime consentDateTime;

    /** HEAD 세대주 / MEMBER 세대원. 모르면 null */
    @Column(name = "household_role", length = 10)
    private String householdRoleCode;

    /** OFFLINE 오프라인 / ONLINE 온라인. 모르면 null */
    @Column(name = "receipt_method", length = 10)
    private String receiptMethodCode;

    /** 가입하면 연결되는 계정. 미가입은 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private Users user;

    @Column(name = "deleted_at")
    private LocalDateTime delDateTime;

    @Builder
    public Resident(Section section, String residentName, LocalDate birthDate, String mobileNumber, LocalDateTime consentDateTime,
                    String householdRoleCode, String receiptMethodCode) {
        this.section = section;
        this.residentName = residentName;
        this.birthDate = birthDate;
        this.mobileNumber = mobileNumber;
        this.consentDateTime = consentDateTime;
        this.householdRoleCode = householdRoleCode;
        this.receiptMethodCode = receiptMethodCode;
    }

    public void link(Users user) {
        this.user = user;
    }

    /** 탈퇴하면 연결을 끊어 같은 사람이 다시 가입할 수 있게 한다 */
    public void unlink() {
        this.user = null;
    }

    public void update(String residentName, LocalDate birthDate, String mobileNumber, LocalDateTime consentDateTime) {
        this.residentName = residentName;
        this.birthDate = birthDate;
        this.mobileNumber = mobileNumber;
        this.consentDateTime = consentDateTime;
    }

    public void updateHousehold(String householdRoleCode, String receiptMethodCode) {
        this.householdRoleCode = householdRoleCode;
        this.receiptMethodCode = receiptMethodCode;
    }

    public void updateSection(Section section) {
        this.section = section;
    }

    public void updateMobileNumber(String mobileNumber) {
        this.mobileNumber = mobileNumber;
    }

    public void delete() {
        this.delDateTime = LocalDateTime.now();
    }
}
