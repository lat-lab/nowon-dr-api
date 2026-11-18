package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.KakaoLoginRequestDto;
import com.companywe.communitydr.api.dto.KakaoLoginResponseDto;
import com.companywe.communitydr.api.dto.KakaoSignupRequestDto;
import com.companywe.communitydr.api.dto.TokenResponseDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.AuthException;
import com.companywe.communitydr.api.kakao.KakaoClient;
import com.companywe.communitydr.api.kakao.KakaoProfile;
import com.companywe.communitydr.api.repository.UsersRepository;
import com.companywe.xergy.commons.RedisUtil;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 카카오 로그인·가입 흐름. 카카오와의 통신은 가짜 KakaoClient 로 대신한다. */
class KakaoAuthServiceTest {
    private static final String SITE = UUID.randomUUID().toString();

    private final KakaoClient kakaoClient = mock(KakaoClient.class);
    private final UsersRepository usersRepository = mock(UsersRepository.class);
    private final SignupService signupService = mock(SignupService.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final RedisUtil redisUtil = mock(RedisUtil.class);
    private final KakaoAuthService service =
            new KakaoAuthService(kakaoClient, usersRepository, signupService, tokenService, redisUtil);

    private final KakaoProfile profile =
            new KakaoProfile("990011", "홍길동", "hong@kakao.com", "+82 10-1234-5678", "길동이");

    private KakaoLoginRequestDto loginRequest(String code) {
        KakaoLoginRequestDto request = new KakaoLoginRequestDto();
        request.setCode(code);
        return request;
    }

    private KakaoSignupRequestDto signupRequest(String token) {
        KakaoSignupRequestDto request = new KakaoSignupRequestDto();
        request.setSignupToken(token);
        request.setSiteUuid(SITE);
        request.setDong("101");
        request.setHo("101");
        request.setAgeGroupCode("40");
        request.setAgreedTermsIds(List.of(1L, 2L, 3L));
        return request;
    }

    @Test
    void 연결_전에는_준비_중으로_답한다() {
        when(kakaoClient.isEnabled()).thenReturn(false);

        assertFalse(service.getConfig().getEnabled());
        assertNull(service.getConfig().getAuthorizeUrl());
        assertEquals(ErrorCode.KAKAO_NOT_READY,
                assertThrows(AuthException.class, () -> service.login(loginRequest("code"))).getErrorCode());
        assertEquals(ErrorCode.KAKAO_NOT_READY,
                assertThrows(AuthException.class, () -> service.signup(signupRequest("token"))).getErrorCode());
        verifyNoInteractions(signupService, tokenService, redisUtil);
    }

    @Test
    void 이미_가입한_카카오_계정이면_바로_토큰을_준다() {
        Users user = mock(Users.class);
        when(kakaoClient.isEnabled()).thenReturn(true);
        when(kakaoClient.getProfile("code")).thenReturn(profile);
        when(usersRepository.findByKakaoIdAndDelFlagFalse("990011")).thenReturn(Optional.of(user));
        when(tokenService.issue(user)).thenReturn(TokenResponseDto.builder().accessToken("a").refreshToken("r").build());

        KakaoLoginResponseDto response = service.login(loginRequest("code"));

        assertTrue(response.getRegistered());
        assertEquals("a", response.getAccessToken());
        assertNull(response.getSignupToken());
        verify(user).updateLastLoginDateTime();
        verifyNoInteractions(redisUtil);
    }

    @Test
    void 가입하지_않은_카카오_계정이면_받은_정보를_보관하고_가입용_토큰을_준다() {
        when(kakaoClient.isEnabled()).thenReturn(true);
        when(kakaoClient.getProfile("code")).thenReturn(profile);
        when(usersRepository.findByKakaoIdAndDelFlagFalse("990011")).thenReturn(Optional.empty());

        KakaoLoginResponseDto response = service.login(loginRequest("code"));

        assertFalse(response.getRegistered());
        assertNotNull(response.getSignupToken());
        assertEquals("홍길동", response.getProfile().getUserName());
        verify(redisUtil).setValue(eq("kakao:signup:" + response.getSignupToken()), contains("990011"), eq(600_000L));
        verifyNoInteractions(tokenService);
    }

    @Test
    void 카카오_가입은_카카오에서_받은_이름과_전화번호로_명단을_대조한다() {
        Users created = mock(Users.class);
        when(kakaoClient.isEnabled()).thenReturn(true);
        when(redisUtil.getValue("kakao:signup:token")).thenReturn(
                "{\"kakaoId\":\"990011\",\"userName\":\"홍길동\",\"email\":\"hong@kakao.com\",\"mobileNumber\":\"+82 10-1234-5678\",\"nickName\":\"길동이\"}");
        when(signupService.register(any(), any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(created);
        when(tokenService.issue(created)).thenReturn(TokenResponseDto.builder().accessToken("a").refreshToken("r").build());

        TokenResponseDto token = service.signup(signupRequest("token"));

        ArgumentCaptor<Users.UsersBuilder> builder = ArgumentCaptor.forClass(Users.UsersBuilder.class);
        verify(signupService).register(eq(UUID.fromString(SITE)), eq("101"), eq("101"),
                eq("홍길동"), eq("01012345678"), eq("40"), eq(List.of(1L, 2L, 3L)),
                eq(Set.of("SERVICE", "PRIVACY", "KAKAO")), builder.capture());
        Users user = builder.getValue().build();
        assertEquals("hong@kakao.com", user.getUserId());
        assertEquals("KAKAO", user.getLoginTypeCode());
        assertEquals("990011", user.getKakaoId());
        assertEquals("길동이", user.getNickName());
        assertNull(user.getPwd());

        assertEquals("a", token.getAccessToken());
        verify(redisUtil).delValue("kakao:signup:token");
    }

    @Test
    void 가입용_토큰이_만료되면_처음부터_다시_해야_한다() {
        when(kakaoClient.isEnabled()).thenReturn(true);
        when(redisUtil.getValue(anyString())).thenReturn(null);

        assertEquals(ErrorCode.KAKAO_SIGNUP_EXPIRED,
                assertThrows(AuthException.class, () -> service.signup(signupRequest("expired"))).getErrorCode());
        verifyNoInteractions(signupService);
    }
}
