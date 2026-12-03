package com.companywe.communitydr.api.kakao;

/** 카카오 로그인 연결 지점. 실제 호출은 {@link RestKakaoClient} 가 한다 */
public interface KakaoClient {

    boolean isEnabled();

    /** 카카오 동의 화면 주소. 쓸 수 없는 상태면 null */
    String getAuthorizeUrl();

    KakaoProfile getProfile(String code);
}
