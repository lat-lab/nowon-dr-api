package com.companywe.communitydr.api.kakao;

import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.AuthException;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;

/**
 * 카카오 REST API 로그인: 동의 화면 → 인가 코드로 토큰 → 사용자 정보. 키나 돌아올 주소가 비어 있으면 "준비 중"으로 동작한다.
 * 동의 화면의 prompt=login 은 다른 카카오 계정으로 로그인할 수 있게 매번 다시 묻게 한다 (카카오톡 앱 안의 브라우저는 지원하지 않아 바로 통과한다).
 */
@Slf4j
@Component
public class RestKakaoClient implements KakaoClient {
    static final String AUTH_HOST = "https://kauth.kakao.com";
    static final String API_HOST = "https://kapi.kakao.com";

    private final RestTemplate restTemplate;
    private final String restApiKey;
    private final String redirectUri;
    private final String clientSecret;

    @Autowired
    public RestKakaoClient(RestTemplateBuilder builder,
                           @Value("${kakao.rest-api-key:}") String restApiKey,
                           @Value("${kakao.redirect-uri:}") String redirectUri,
                           @Value("${kakao.client-secret:}") String clientSecret) {
        this(builder.setConnectTimeout(Duration.ofSeconds(5)).setReadTimeout(Duration.ofSeconds(5)).build(),
                restApiKey, redirectUri, clientSecret);
    }

    RestKakaoClient(RestTemplate restTemplate, String restApiKey, String redirectUri, String clientSecret) {
        this.restTemplate = restTemplate;
        this.restApiKey = trim(restApiKey);
        this.redirectUri = trim(redirectUri);
        this.clientSecret = trim(clientSecret);
    }

    @Override
    public boolean isEnabled() {
        return !restApiKey.isEmpty() && !redirectUri.isEmpty();
    }

    @Override
    public String getAuthorizeUrl() {
        if (!isEnabled()) return null;
        return UriComponentsBuilder.fromHttpUrl(AUTH_HOST + "/oauth/authorize")
                .queryParam("client_id", restApiKey)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .queryParam("prompt", "login")
                .encode()
                .toUriString();
    }

    @Override
    public KakaoProfile getProfile(String code) {
        if (!isEnabled()) {
            throw new AuthException(ErrorCode.KAKAO_NOT_READY);
        }
        try {
            return toProfile(requestUser(requestAccessToken(code)));
        } catch (RestClientResponseException e) {
            // 카카오 오류 본문에는 KOE 코드와 원인이 들어 있다 (인가 코드·토큰은 들어 있지 않다)
            log.warn("카카오 로그인 실패: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new AuthException(ErrorCode.KAKAO_LOGIN_FAILED);
        } catch (RestClientException e) {
            log.warn("카카오 로그인 실패: {}", e.getMessage());
            throw new AuthException(ErrorCode.KAKAO_LOGIN_FAILED);
        }
    }

    private String requestAccessToken(String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", restApiKey);
        form.add("redirect_uri", redirectUri);
        form.add("code", code);
        if (!clientSecret.isEmpty()) {
            form.add("client_secret", clientSecret);
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        JsonNode body = restTemplate.postForObject(AUTH_HOST + "/oauth/token", new HttpEntity<>(form, headers), JsonNode.class);

        String accessToken = text(body, "access_token");
        if (accessToken == null) {
            log.warn("카카오 로그인 실패: 토큰 응답에 access_token 이 없습니다");
            throw new AuthException(ErrorCode.KAKAO_LOGIN_FAILED);
        }
        return accessToken;
    }

    private JsonNode requestUser(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        return restTemplate.exchange(API_HOST + "/v2/user/me", HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class)
                .getBody();
    }

    static KakaoProfile toProfile(JsonNode user) {
        String kakaoId = text(user, "id");
        if (kakaoId == null) {
            log.warn("카카오 로그인 실패: 사용자 정보에 회원번호(id)가 없습니다");
            throw new AuthException(ErrorCode.KAKAO_LOGIN_FAILED);
        }
        JsonNode account = user.path("kakao_account");
        String nickName = text(account.path("profile"), "nickname");
        if (nickName == null) {
            nickName = text(user.path("properties"), "nickname");
        }
        return new KakaoProfile(kakaoId,
                text(account, "name"),
                text(account, "email"),
                toDomesticNumber(text(account, "phone_number")),
                nickName);
    }

    /** "+82 10-1234-5678" → "010-1234-5678" */
    static String toDomesticNumber(String phoneNumber) {
        if (phoneNumber == null) return null;
        return phoneNumber.trim().replaceFirst("^\\+82\\s*-?\\s*", "0");
    }

    private static String text(JsonNode node, String field) {
        if (node == null) return null;
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) return null;
        String text = value.asText().trim();
        return text.isEmpty() ? null : text;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
