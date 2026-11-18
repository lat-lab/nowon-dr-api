package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Household;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.HouseholdRepository;
import com.companywe.communitydr.api.util.MobileNumberCipher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 가입 인증: 이름, 동·호수, 전화번호 세 가지가 모두 맞아야 한다 */
class HouseholdMatcherTest {
    private static final UUID SITE = UUID.randomUUID();

    private final MobileNumberCipher cipher = new MobileNumberCipher(Base64.getEncoder().encodeToString(new byte[32]));
    private final HouseholdRepository repository = mock(HouseholdRepository.class);
    private final HouseholdMatcher matcher = new HouseholdMatcher(repository, cipher);

    private Household household;

    @BeforeEach
    void setUp() {
        household = mock(Household.class);
        when(household.getHouseholdName()).thenReturn("홍길동");
        when(household.getMobileNumber()).thenReturn(cipher.encrypt("010-1234-5678"));
        when(household.getUser()).thenReturn(null);
        when(repository.findBySite_SiteUuidAndDongAndHoAndDelFlagFalse(SITE, "101", "101"))
                .thenReturn(Optional.of(household));
    }

    @Test
    void 세_가지가_모두_맞으면_세대를_돌려준다() {
        assertSame(household, matcher.match(SITE, "101", "101", "홍길동", "010-1234-5678"));
    }

    @Test
    void 전화번호는_하이픈이나_공백이_달라도_같은_번호로_본다() {
        assertSame(household, matcher.match(SITE, " 101 ", "101", " 홍길동 ", "01012345678"));
    }

    @Test
    void 명단의_전화번호가_아직_평문이어도_대조된다() {
        when(household.getMobileNumber()).thenReturn("010-1234-5678");
        assertSame(household, matcher.match(SITE, "101", "101", "홍길동", "010-1234-5678"));
    }

    @Test
    void 이름이_다르면_가입할_수_없다() {
        assertNotMatched(() -> matcher.match(SITE, "101", "101", "홍길순", "010-1234-5678"));
    }

    @Test
    void 전화번호가_다르면_가입할_수_없다() {
        assertNotMatched(() -> matcher.match(SITE, "101", "101", "홍길동", "010-1234-0000"));
    }

    @Test
    void 명단에_없는_동호수면_가입할_수_없다() {
        when(repository.findBySite_SiteUuidAndDongAndHoAndDelFlagFalse(SITE, "101", "999")).thenReturn(Optional.empty());
        assertNotMatched(() -> matcher.match(SITE, "101", "999", "홍길동", "010-1234-5678"));
    }

    @Test
    void 이름이나_전화번호가_비어_있으면_가입할_수_없다() {
        assertNotMatched(() -> matcher.match(SITE, "101", "101", "", "010-1234-5678"));
        assertNotMatched(() -> matcher.match(SITE, "101", "101", "홍길동", null));
    }

    @Test
    void 명단에_전화번호가_없는_세대는_가입할_수_없다() {
        when(household.getMobileNumber()).thenReturn(null);
        assertNotMatched(() -> matcher.match(SITE, "101", "101", "홍길동", ""));
    }

    @Test
    void 이미_가입된_세대는_다시_가입할_수_없다() {
        when(household.getUser()).thenReturn(mock(Users.class));
        UserException e = assertThrows(UserException.class,
                () -> matcher.match(SITE, "101", "101", "홍길동", "010-1234-5678"));
        assertEquals(ErrorCode.ALREADY_JOINED_HOUSEHOLD, e.getErrorCode());
    }

    @Test
    void 이미_가입된_세대라도_정보가_틀린_사람에게는_불일치로만_알린다() {
        when(household.getUser()).thenReturn(mock(Users.class));
        assertNotMatched(() -> matcher.match(SITE, "101", "101", "다른사람", "010-9999-9999"));
    }

    private static void assertNotMatched(org.junit.jupiter.api.function.Executable executable) {
        UserException e = assertThrows(UserException.class, executable);
        assertEquals(ErrorCode.HOUSEHOLD_NOT_MATCHED, e.getErrorCode());
    }
}
