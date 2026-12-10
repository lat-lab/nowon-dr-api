package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Resident;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.repository.ResidentRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HouseholdHeadGuardTest {
    private static final UUID SECTION = UUID.randomUUID(), USER = UUID.randomUUID();

    private final ResidentRepository residentRepository = mock(ResidentRepository.class);
    private final UsersRepository usersRepository = mock(UsersRepository.class);
    private final HouseholdHeadGuard guard = new HouseholdHeadGuard(residentRepository, usersRepository);

    private static Resident listed(long id, String householdRoleCode, Users user) {
        Resident resident = mock(Resident.class);
        when(resident.getResidentId()).thenReturn(id);
        when(resident.getHouseholdRoleCode()).thenReturn(householdRoleCode);
        when(resident.getUser()).thenReturn(user);
        return resident;
    }

    private static Users account(UUID userUuid) {
        Users user = mock(Users.class);
        when(user.getUserUuid()).thenReturn(userUuid);
        return user;
    }

    @Test
    void 명단의_다른_줄이_세대주면_세대주가_있다() {
        List<Resident> residents = List.of(listed(1L, "HEAD", null), listed(2L, "MEMBER", null));
        when(residentRepository.findAllBySection_SectionUuidAndDelDateTimeIsNull(SECTION)).thenReturn(residents);

        assertTrue(guard.hasOtherHead(SECTION, null, null));
        assertTrue(guard.hasOtherHead(SECTION, 2L, null));
        // 세대주인 줄 자신은 겹치는 것이 아니다
        assertFalse(guard.hasOtherHead(SECTION, 1L, null));
    }

    @Test
    void 가입한_다른_계정이_세대주면_세대주가_있다() {
        when(residentRepository.findAllBySection_SectionUuidAndDelDateTimeIsNull(SECTION)).thenReturn(List.of());
        List<Users> heads = List.of(account(USER));
        when(usersRepository.findHeadsBySection(SECTION)).thenReturn(heads);

        assertTrue(guard.hasOtherHead(SECTION, null, null));
        assertTrue(guard.hasOtherHead(SECTION, null, UUID.randomUUID()));
        assertFalse(guard.hasOtherHead(SECTION, null, USER));
    }

    @Test
    void 명단_줄에_연결된_계정은_그_줄과_같은_사람이다() {
        Users user = account(USER);
        List<Resident> residents = List.of(listed(1L, "HEAD", user));
        when(residentRepository.findAllBySection_SectionUuidAndDelDateTimeIsNull(SECTION)).thenReturn(residents);
        when(usersRepository.findHeadsBySection(SECTION)).thenReturn(List.of(user));

        assertFalse(guard.hasOtherHead(SECTION, null, USER));
        assertFalse(guard.hasOtherHead(SECTION, 1L, USER));
        assertTrue(guard.hasOtherHead(SECTION, null, null));
    }

    @Test
    void 세대주가_없으면_겹치지_않는다() {
        List<Resident> residents = List.of(listed(1L, "MEMBER", null), listed(2L, null, null));
        when(residentRepository.findAllBySection_SectionUuidAndDelDateTimeIsNull(SECTION)).thenReturn(residents);

        assertFalse(guard.hasOtherHead(SECTION, null, null));
    }
}
