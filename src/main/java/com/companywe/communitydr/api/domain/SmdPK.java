package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EqualsAndHashCode
public class SmdPK implements Serializable {
    private String deviceId;
    private LocalDateTime timestamp;
}
