package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Resident;
import com.companywe.communitydr.api.domain.Section;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.CreditHistoryRepository;
import com.companywe.communitydr.api.repository.SectionRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import com.companywe.communitydr.api.repository.SiteRepository;
import com.companywe.communitydr.api.repository.TermsRepository;
import com.companywe.communitydr.api.repository.UserTermsAgreementRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 가입할 때의 구분(세대주·세대원) 처리 */
class SignupServiceTest {
    private static final UUID SITE = UUID.randomUUID(), SECTION = UUID.randomUUID();

    private final UsersRepository usersRepository = mock(UsersRepository.class);
    private final SectionRepository sectionRepository = mock(SectionRepository.class);
    private final SiteDrConfigRepository siteDrConfigRepository = mock(SiteDrConfigRepository.class);
    private final TermsRepository termsRepository = mock(TermsRepository.class);
    private final ResidentMatcher residentMatcher = mock(ResidentMatcher.class);
    private final HouseholdHeadGuard householdHeadGuard = mock(HouseholdHeadGuard.class);
    private final SignupService service = new SignupService(usersRepository, mock(SiteRepository.class), sectionRepository,
            siteDrConfigRepository, termsRepository, mock(UserTermsAgreementRepository.class), mock(CreditHistoryRepository.class),
            residentMatcher, householdHeadGuard, mock(BCryptPasswordEncoder.class));

    @BeforeEach
    void setUp() {
        Section section = mock(Section.class);
        when(section.getSectionUuid()).thenReturn(SECTION);
        when(section.getSite()).thenReturn(mock(Site.class));
        when(siteDrConfigRepository.existsById(SITE)).thenReturn(true);
        when(siteDrConfigRepository.findByIdForUpdate(any())).thenReturn(Optional.empty());
        when(termsRepository.findAllByOrderByTermsIdAsc()).thenReturn(List.of());
        when(sectionRepository.findHousehold(any(), anyString(), anyString())).thenReturn(Optional.of(section));
        when(residentMatcher.match(any(), anyString(), any())).thenReturn(Optional.empty());
        when(usersRepository.saveAndFlush(any(Users.class))).thenAnswer(call -> call.getArgument(0));
    }

    private Users register(String householdRoleCode) {
        return service.register(SITE, "101", "201", "김주민", "01012345678", "1985-03-15", householdRoleCode, List.of(), Set.of(),
                Users.builder().userId("resident@example.com").userName("김주민"));
    }

    private Resident listed(String householdRoleCode) {
        Resident resident = mock(Resident.class);
        when(resident.getResidentId()).thenReturn(7L);
        when(resident.getHouseholdRoleCode()).thenReturn(householdRoleCode);
        when(residentMatcher.match(any(), anyString(), any())).thenReturn(Optional.of(resident));
        return resident;
    }

    @Test
    void 구분을_고르지_않으면_가입할_수_없다() {
        assertEquals(ErrorCode.INVALID_PARAMETER, assertThrows(CommonException.class, () -> register(null)).getErrorCode());
        assertEquals(ErrorCode.INVALID_PARAMETER, assertThrows(CommonException.class, () -> register("가족")).getErrorCode());
    }

    @Test
    void 고른_구분으로_가입된다() {
        assertEquals("HEAD", register("HEAD").getHouseholdRoleCode());
        assertEquals("MEMBER", register("MEMBER").getHouseholdRoleCode());
    }

    @Test
    void 세대에_세대주가_이미_있으면_세대주로_가입할_수_없다() {
        when(householdHeadGuard.hasOtherHead(SECTION, null, null)).thenReturn(true);

        assertEquals(ErrorCode.HOUSEHOLD_HEAD_EXISTS, assertThrows(UserException.class, () -> register("HEAD")).getErrorCode());
        verify(usersRepository, never()).saveAndFlush(any());
        // 세대원으로는 가입할 수 있다
        assertEquals("MEMBER", register("MEMBER").getHouseholdRoleCode());
    }

    @Test
    void 명단에_구분이_적혀_있으면_명단의_값으로_가입된다() {
        Resident resident = listed("MEMBER");

        Users user = register("HEAD");

        assertEquals("MEMBER", user.getHouseholdRoleCode());
        verify(resident).link(user);
        verify(resident, never()).updateHousehold(any(), any());
    }

    @Test
    void 명단에_구분이_비어_있으면_고른_값으로_명단도_채운다() {
        Resident resident = listed(null);

        Users user = register("HEAD");

        assertEquals("HEAD", user.getHouseholdRoleCode());
        // 자신의 명단 줄은 겹치는 세대주로 보지 않는다
        verify(householdHeadGuard).hasOtherHead(SECTION, 7L, null);
        verify(resident).updateHousehold("HEAD", null);
    }
}
