package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.io.Serializable;
import java.util.UUID;

@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EqualsAndHashCode
public class UsersSiteGroupPK implements Serializable {
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private UUID user;
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private UUID site;
}
