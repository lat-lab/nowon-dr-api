package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

/** 오류 메시지 */
@Entity
@Getter
@Table(name = "err_msg_mng")
@IdClass(ErrorMessageManagementPK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ErrorMessageManagement {

    @Id
    @Column(name = "err_code", length = 20)
    private String code;

    @Id
    @Column(name = "lang", length = 5)
    private String lang;

    @Column(name = "err_nm", length = 50)
    private String name;

    @Column(name = "err_msg", length = 200)
    private String message;
}
