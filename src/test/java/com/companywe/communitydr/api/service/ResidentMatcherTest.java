package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Resident;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.ResidentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ResidentMatcherTest {
    private static final UUID SECTION = UUID.randomUUID();
    private static final LocalDate BIRTH = LocalDate.of(1985, 3, 15);

    private final ResidentRepository repository = mock(ResidentRepository.class);
    private final ResidentMatcher matcher = new ResidentMatcher(repository);

    private Resident resident;

    @BeforeEach
    void setUp() {
        resident = resident("홍길동", BIRTH, null);
        when(repository.findAllBySectionForUpdate(SECTION)).thenReturn(List.of(resident));
    }

    private static Resident resident(String name, LocalDate birthDate, Users user) {
        Resident resident = mock(Resident.class);
        when(resident.getResidentName()).thenReturn(name);
        when(resident.getBirthDate()).thenReturn(birthDate);
        when(resident.getUser()).thenReturn(user);
        return resident;
    }

    @Test
    void 이름과_생년월일이_모두_맞으면_그_줄을_돌려준다() {
        assertSame(resident, matcher.match(SECTION, "홍길동", BIRTH).orElseThrow());
    }

    @Test
    void 이름의_공백은_무시한다() {
        assertSame(resident, matcher.match(SECTION, " 홍 길동 ", BIRTH).orElseThrow());
    }

    @Test
    void 전화번호는_대조하지_않는다_명단에_전화번호가_없어도_맞는다() {
        when(resident.getMobileNumber()).thenReturn(null);
        assertSame(resident, matcher.match(SECTION, "홍길동", BIRTH).orElseThrow());
    }

    @Test
    void 한_세대에_여러_명이_있으면_맞는_사람의_줄을_찾는다() {
        Resident family = resident("홍길순", LocalDate.of(2001, 7, 1), null);
        when(repository.findAllBySectionForUpdate(SECTION)).thenReturn(List.of(resident, family));

        assertSame(family, matcher.match(SECTION, "홍길순", LocalDate.of(2001, 7, 1)).orElseThrow());
    }

    @Test
    void 이름이나_생년월일이_다르면_맞는_줄이_없다_오류가_아니라_확인_중으로_가입된다() {
        assertTrue(matcher.match(SECTION, "홍길순", BIRTH).isEmpty());
        assertTrue(matcher.match(SECTION, "홍길동", BIRTH.plusDays(1)).isEmpty());
    }

    @Test
    void 명단이_없는_세대는_맞는_줄이_없다() {
        UUID other = UUID.randomUUID();
        when(repository.findAllBySectionForUpdate(other)).thenReturn(List.of());
        assertTrue(matcher.match(other, "홍길동", BIRTH).isEmpty());
    }

    @Test
    void 이름이나_생년월일이_비어_있으면_맞는_줄이_없다() {
        assertTrue(matcher.match(SECTION, "", BIRTH).isEmpty());
        assertTrue(matcher.match(SECTION, "홍길동", null).isEmpty());
    }

    @Test
    void 명단에_생년월일이_없는_줄은_대조되지_않는다() {
        when(resident.getBirthDate()).thenReturn(null);
        assertTrue(matcher.match(SECTION, "홍길동", BIRTH).isEmpty());
        assertTrue(matcher.match(SECTION, "홍길동", null).isEmpty());
    }

    @Test
    void 맞는_줄에_이미_계정이_연결돼_있으면_다시_가입할_수_없다() {
        when(resident.getUser()).thenReturn(mock(Users.class));
        UserException e = assertThrows(UserException.class, () -> matcher.match(SECTION, "홍길동", BIRTH));
        assertEquals(ErrorCode.ALREADY_JOINED_RESIDENT, e.getErrorCode());
    }

    @Test
    void 이미_가입한_사람이_있어도_정보가_다른_사람은_확인_중으로_가입된다() {
        when(resident.getUser()).thenReturn(mock(Users.class));
        assertTrue(matcher.match(SECTION, "다른사람", LocalDate.of(1990, 1, 1)).isEmpty());
    }

    @Test
    void 전화번호를_화면에_보이는_모양으로_맞춘다() {
        assertEquals("010-1234-5678", ResidentMatcher.formatMobile("01012345678"));
        assertEquals("010-1234-5678", ResidentMatcher.formatMobile("+82 10-1234-5678"));
        assertEquals("011-123-4567", ResidentMatcher.formatMobile("0111234567"));
    }
}
