package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.Resident;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.repository.ResidentRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/** 세대주는 세대당 1명. 사전 등록 명단과 계정(확인 중·승인)을 함께 본다. 명단 줄에 연결된 계정은 그 줄과 같은 사람이다 */
@Component
@RequiredArgsConstructor
public class HouseholdHeadGuard {
    private final ResidentRepository residentRepository;
    private final UsersRepository usersRepository;

    /** 이 사람(명단 줄 selfResidentId, 계정 selfUserUuid. 없으면 null) 말고 세대주가 있는지 */
    public boolean hasOtherHead(UUID sectionUuid, Long selfResidentId, UUID selfUserUuid) {
        boolean listed = residentRepository.findAllBySection_SectionUuidAndDelDateTimeIsNull(sectionUuid).stream()
                .anyMatch(resident -> CommCd.HouseholdRole.HEAD.equals(resident.getHouseholdRoleCode())
                        && !resident.getResidentId().equals(selfResidentId)
                        && !isLinked(resident, selfUserUuid));
        return listed || findHeadAccount(sectionUuid)
                .filter(user -> !user.getUserUuid().equals(selfUserUuid))
                .isPresent();
    }

    public Optional<Users> findHeadAccount(UUID sectionUuid) {
        return usersRepository.findHeadsBySection(sectionUuid).stream().findFirst();
    }

    public static boolean isLinked(Resident resident, UUID userUuid) {
        Users user = resident.getUser();
        return userUuid != null && user != null && !user.isDeleted() && userUuid.equals(user.getUserUuid());
    }
}
