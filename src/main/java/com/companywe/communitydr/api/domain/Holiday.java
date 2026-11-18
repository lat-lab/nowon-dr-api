package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** 공휴일. 발령 가능일과 기준부하 참고일 판정에 쓴다 */
@Entity
@Getter
@Table(name = "holiday")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Holiday {

    @Id
    @Column(name = "date")
    private LocalDate date;

    @Column(name = "name", length = 50)
    private String name;
}
