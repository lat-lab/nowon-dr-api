package com.companywe.communitydr.api.constant;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum PermissionCd {
    SYSTEM_ADMIN(1L),
    BUILDING_ADMIN(2L),
    MEMBER(3L);

    private Long id;

    public String role() {
        return "ROLE_" + name();
    }

    /** dr_user.role 에 적힌 이름으로 찾는다 */
    public static PermissionCd ofName(String name) {
        for (PermissionCd cd : values()) {
            if (cd.name().equals(name)) return cd;
        }
        return null;
    }

    public static PermissionCd of(Long id) {
        for (PermissionCd cd : values()) {
            if (cd.id.equals(id)) return cd;
        }
        return null;
    }
}
