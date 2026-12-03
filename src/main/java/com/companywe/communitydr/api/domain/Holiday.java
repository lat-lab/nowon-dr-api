package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/** 캠페인을 발령할 수 있는 날인지 판정하는 데 쓴다 */
@Entity
@Getter
@Table(name = "dr_holiday")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Holiday {

    @Id
    @Column(name = "date")
    private LocalDate date;

    @Column(name = "name", length = 50)
    private String name;
}
