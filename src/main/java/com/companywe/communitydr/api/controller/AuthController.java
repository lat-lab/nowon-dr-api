package com.companywe.communitydr.api.controller;

import com.companywe.communitydr.api.dto.KakaoLoginRequestDto;
import com.companywe.communitydr.api.dto.KakaoSignupRequestDto;
import com.companywe.communitydr.api.dto.LoginRequestDto;
import com.companywe.communitydr.api.dto.PasswordChangeRequestDto;
import com.companywe.communitydr.api.dto.SignupRequestDto;
import com.companywe.communitydr.api.dto.WithdrawRequestDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.service.AuthService;
import com.companywe.communitydr.api.service.HouseholdService;
import com.companywe.communitydr.api.service.KakaoAuthService;
import com.companywe.communitydr.api.service.SignupService;
import com.companywe.xergy.commons.ResponseUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final SignupService signupService;
    private final HouseholdService householdService;
    private final KakaoAuthService kakaoAuthService;

    // ----- 로그인 -----
    @PostMapping("/login")
    public ResponseEntity login(@RequestBody LoginRequestDto request, HttpServletRequest httpRequest) {
        return ResponseUtil.SUCCESS(authService.login(request, httpRequest));
    }

    @PostMapping("/reissue")
    public ResponseEntity reissue() {
        return ResponseUtil.SUCCESS(authService.reissue());
    }

    @GetMapping("/logout")
    public ResponseEntity logout(HttpServletRequest httpRequest) {
        authService.logout(httpRequest);
        return ResponseUtil.SUCCESS();
    }

    @GetMapping("/user-info")
    public ResponseEntity getUserInfo() {
        return ResponseUtil.SUCCESS(authService.getUserInfo());
    }

    // ----- 회원가입 -----
    @GetMapping("/signup/options")
    public ResponseEntity getSignupOptions() {
        return ResponseUtil.SUCCESS(signupService.getOptions());
    }

    @GetMapping("/signup/households")
    public ResponseEntity getSignupHouseholds(@RequestParam String siteUuid) {
        UUID uuid;
        try {
            uuid = UUID.fromString(siteUuid);
        } catch (Exception e) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
        return ResponseUtil.SUCCESS(householdService.getDongHoOptions(uuid));
    }

    @GetMapping("/terms/{termsId}")
    public ResponseEntity getTerms(@PathVariable Long termsId) {
        return ResponseUtil.SUCCESS(signupService.getTerms(termsId));
    }

    @PostMapping("/signup")
    public ResponseEntity signup(@RequestBody SignupRequestDto request) {
        signupService.signup(request);
        return ResponseUtil.SUCCESS();
    }

    // ----- 카카오 (받을 준비) -----
    @GetMapping("/kakao/config")
    public ResponseEntity getKakaoConfig() {
        return ResponseUtil.SUCCESS(kakaoAuthService.getConfig());
    }

    @PostMapping("/kakao/login")
    public ResponseEntity kakaoLogin(@RequestBody KakaoLoginRequestDto request) {
        return ResponseUtil.SUCCESS(kakaoAuthService.login(request));
    }

    @PostMapping("/kakao/signup")
    public ResponseEntity kakaoSignup(@RequestBody KakaoSignupRequestDto request) {
        return ResponseUtil.SUCCESS(kakaoAuthService.signup(request));
    }

    // ----- 내 계정 -----
    @PutMapping("/password")
    public ResponseEntity changePassword(@RequestBody PasswordChangeRequestDto request) {
        authService.changePassword(request);
        return ResponseUtil.SUCCESS();
    }

    @PostMapping("/withdraw")
    public ResponseEntity withdraw(@RequestBody(required = false) WithdrawRequestDto request, HttpServletRequest httpRequest) {
        authService.withdraw(request, httpRequest);
        return ResponseUtil.SUCCESS();
    }
}
