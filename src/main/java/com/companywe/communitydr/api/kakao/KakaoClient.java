package com.companywe.communitydr.api.kakao;

/**
 * 카카오 로그인 연결 지점.
 * 지금은 받을 준비만 되어 있다({@link PendingKakaoClient}).
 * 카카오 앱 키를 받으면 이 인터페이스를 구현한 실제 호출 클래스를 추가하고 PendingKakaoClient 를 대신하게 한다.
 * 로그인·가입 흐름(KakaoAuthService)은 그대로 쓴다.
 */
public interface KakaoClient {

    /** 카카오 로그인을 쓸 수 있는 상태인지 */
    boolean isEnabled();

    /** 카카오 동의 화면 주소. 쓸 수 없는 상태면 null */
    String getAuthorizeUrl();

    /** 인가 코드로 카카오 사용자 정보를 받아 온다 */
    KakaoProfile getProfile(String code);
}
