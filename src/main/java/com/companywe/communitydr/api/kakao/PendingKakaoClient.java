package com.companywe.communitydr.api.kakao;

import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.AuthException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 카카오 연결 전에 쓰는 자리 구현. 항상 "준비 중"으로 답한다.
 * 키를 넣을 자리는 application.yml 의 kakao.rest-api-key, kakao.redirect-uri (.env 의 KAKAO_REST_API_KEY, KAKAO_REDIRECT_URI).
 */
@Component
public class PendingKakaoClient implements KakaoClient {

    @Value("${kakao.rest-api-key:}")
    private String restApiKey;

    @Value("${kakao.redirect-uri:}")
    private String redirectUri;

    @Override
    public boolean isEnabled() {
        // 실제 호출 클래스가 들어오기 전까지는 키가 있어도 쓸 수 없다
        return false;
    }

    @Override
    public String getAuthorizeUrl() {
        return null;
    }

    @Override
    public KakaoProfile getProfile(String code) {
        throw new AuthException(ErrorCode.KAKAO_NOT_READY);
    }
}
