package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.KakaoConfigResponseDto;
import com.companywe.communitydr.api.dto.KakaoLoginRequestDto;
import com.companywe.communitydr.api.dto.KakaoLoginResponseDto;
import com.companywe.communitydr.api.dto.KakaoSignupRequestDto;
import com.companywe.communitydr.api.dto.TokenResponseDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.AuthException;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.kakao.KakaoClient;
import com.companywe.communitydr.api.kakao.KakaoProfile;
import com.companywe.communitydr.api.repository.UsersRepository;
import com.companywe.communitydr.api.util.MobileNumberCipher;
import com.companywe.xergy.commons.RedisUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

/**
 * 카카오 로그인·회원가입 흐름.
 * 카카오와 실제로 통신하는 부분은 KakaoClient 뒤에 있고, 지금은 "준비 중"으로 답하는 구현이 연결되어 있다.
 *
 * 1) login(code): 카카오 정보를 받아, 이미 가입한 계정이면 토큰을 주고
 *    아니면 받은 정보를 10분 동안 보관한 뒤 가입용 임시 토큰을 준다.
 * 2) signup: 임시 토큰 + 동·호수를 받아 명단과 대조(이름·전화번호는 카카오에서 받은 값)하고 가입시킨다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class KakaoAuthService {
    private static final String SIGNUP_KEY_PREFIX = "kakao:signup:";
    private static final long SIGNUP_VALID_MILLIS = 10 * 60 * 1000L;

    private final KakaoClient kakaoClient;
    private final UsersRepository usersRepository;
    private final SignupService signupService;
    private final TokenService tokenService;
    private final RedisUtil redisUtil;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public KakaoConfigResponseDto getConfig() {
        boolean enabled = kakaoClient.isEnabled();
        return KakaoConfigResponseDto.builder()
                .enabled(enabled)
                .authorizeUrl(enabled ? kakaoClient.getAuthorizeUrl() : null)
                .build();
    }

    @Transactional
    public KakaoLoginResponseDto login(KakaoLoginRequestDto request) {
        if (!kakaoClient.isEnabled()) {
            throw new AuthException(ErrorCode.KAKAO_NOT_READY);
        }
        if (request == null || request.getCode() == null || request.getCode().isBlank()) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }

        KakaoProfile profile = kakaoClient.getProfile(request.getCode());

        Users user = usersRepository.findByKakaoIdAndDelFlagFalse(profile.getKakaoId()).orElse(null);
        if (user != null) {
            user.updateLastLoginDateTime();
            TokenResponseDto token = tokenService.issue(user);
            return KakaoLoginResponseDto.builder()
                    .registered(true)
                    .accessToken(token.getAccessToken())
                    .refreshToken(token.getRefreshToken())
                    .build();
        }

        String signupToken = UUID.randomUUID().toString();
        redisUtil.setValue(SIGNUP_KEY_PREFIX + signupToken, toJson(profile), SIGNUP_VALID_MILLIS);
        return KakaoLoginResponseDto.builder()
                .registered(false)
                .signupToken(signupToken)
                .profile(new KakaoLoginResponseDto.ProfileDto(profile.getUserName(), profile.getMobileNumber(),
                        profile.getEmail(), profile.getNickName()))
                .build();
    }

    @Transactional
    public TokenResponseDto signup(KakaoSignupRequestDto request) {
        if (!kakaoClient.isEnabled()) {
            throw new AuthException(ErrorCode.KAKAO_NOT_READY);
        }
        if (request == null || isBlank(request.getSignupToken()) || isBlank(request.getDong()) || isBlank(request.getHo())) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }

        String key = SIGNUP_KEY_PREFIX + request.getSignupToken();
        String json = redisUtil.getValue(key);
        if (json == null) {
            throw new AuthException(ErrorCode.KAKAO_SIGNUP_EXPIRED);
        }
        KakaoProfile profile = fromJson(json);

        UUID siteUuid;
        try {
            siteUuid = UUID.fromString(request.getSiteUuid());
        } catch (Exception e) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }

        // 아이디는 카카오 이메일. 이메일을 받지 못했으면 카카오 회원번호로 만든다
        String userId = isBlank(profile.getEmail()) ? "kakao_" + profile.getKakaoId() : profile.getEmail().trim();

        Users user = signupService.register(
                siteUuid, request.getDong(), request.getHo(),
                profile.getUserName(), MobileNumberCipher.normalize(profile.getMobileNumber()), request.getAgeGroupCode(),
                request.getAgreedTermsIds(),
                Set.of(CommCd.TermsTyp.SERVICE, CommCd.TermsTyp.PRIVACY, CommCd.TermsTyp.KAKAO),
                Users.builder()
                        .userId(userId)
                        .userName(profile.getUserName())
                        .email(profile.getEmail())
                        .loginTypeCode(CommCd.LoginTyp.KAKAO)
                        .kakaoId(profile.getKakaoId())
                        .nickName(profile.getNickName()));

        redisUtil.delValue(key);
        return tokenService.issue(user);
    }

    private String toJson(KakaoProfile profile) {
        try {
            return objectMapper.writeValueAsString(profile);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private KakaoProfile fromJson(String json) {
        try {
            return objectMapper.readValue(json, KakaoProfile.class);
        } catch (Exception e) {
            throw new AuthException(ErrorCode.KAKAO_SIGNUP_EXPIRED);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
