package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** name 이 서버 ErrorCode 의 이름과 같다 */
@Entity
@Getter
@Table(name = "dr_error_message")
@IdClass(ErrorMessageManagementPK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ErrorMessageManagement {

    @Id
    @Column(name = "code", length = 20)
    private String code;

    @Id
    @Column(name = "lang", length = 5)
    private String lang;

    @Column(name = "name", length = 50)
    private String name;

    @Column(name = "message", length = 200)
    private String message;
}
