package com.companywe.communitydr.api.kakao;

import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.AuthException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class RestKakaoClientTest {
    private static final String REDIRECT = "http://localhost/kakao/callback";
    private static final String USER_JSON = """
            {"id": 4012345678,
             "properties": {"nickname": "옛닉네임"},
             "kakao_account": {
               "profile": {"nickname": "동권"},
               "name": "김카카오",
               "email": "tester@kakao.com",
               "phone_number": "+82 10-1234-5678"}}
            """;

    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

    private RestKakaoClient client(String key, String redirect, String secret) {
        return new RestKakaoClient(restTemplate, key, redirect, secret);
    }

    @Test
    void 키나_돌아올_주소가_비어_있으면_준비_중이다() {
        assertFalse(client("", REDIRECT, "s").isEnabled());
        assertFalse(client("key", " ", "s").isEnabled());
        assertNull(client("", REDIRECT, "s").getAuthorizeUrl());
        assertEquals(ErrorCode.KAKAO_NOT_READY,
                assertThrows(AuthException.class, () -> client("", REDIRECT, "s").getProfile("code")).getErrorCode());
        server.verify();
    }

    @Test
    void 동의_화면_주소를_만든다_카카오_계정을_매번_다시_묻는다() {
        RestKakaoClient client = client("key123", REDIRECT, "s");

        assertTrue(client.isEnabled());
        assertEquals("https://kauth.kakao.com/oauth/authorize?client_id=key123"
                        + "&redirect_uri=http://localhost/kakao/callback&response_type=code&prompt=login",
                client.getAuthorizeUrl());
    }

    @Test
    void 인가_코드로_토큰을_받고_사용자_정보를_꺼낸다() {
        server.expect(requestTo("https://kauth.kakao.com/oauth/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formDataContains(Map.of(
                        "grant_type", "authorization_code",
                        "client_id", "key123",
                        "redirect_uri", REDIRECT,
                        "code", "auth-code",
                        "client_secret", "secret123")))
                .andRespond(withSuccess("{\"access_token\":\"tok\",\"token_type\":\"bearer\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://kapi.kakao.com/v2/user/me"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer tok"))
                .andRespond(withSuccess(USER_JSON, MediaType.APPLICATION_JSON));

        KakaoProfile profile = client("key123", REDIRECT, "secret123").getProfile("auth-code");

        server.verify();
        assertEquals("4012345678", profile.getKakaoId());
        assertEquals("김카카오", profile.getUserName());
        assertEquals("tester@kakao.com", profile.getEmail());
        assertEquals("010-1234-5678", profile.getMobileNumber());
        assertEquals("동권", profile.getNickName());
    }

    @Test
    void 시크릿이_비어_있으면_보내지_않는다() {
        server.expect(requestTo("https://kauth.kakao.com/oauth/token"))
                .andExpect(request -> assertFalse(request.getBody().toString().contains("client_secret")))
                .andRespond(withSuccess("{\"access_token\":\"tok\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://kapi.kakao.com/v2/user/me"))
                .andRespond(withSuccess("{\"id\": 1}", MediaType.APPLICATION_JSON));

        KakaoProfile profile = client("key123", REDIRECT, "").getProfile("auth-code");

        server.verify();
        assertEquals("1", profile.getKakaoId());
        assertNull(profile.getUserName());
        assertNull(profile.getMobileNumber());
    }

    @Test
    void 카카오가_오류를_주면_로그인_실패로_답한다() {
        server.expect(requestTo("https://kauth.kakao.com/oauth/token"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"invalid_grant\",\"error_code\":\"KOE320\"}"));

        AuthException e = assertThrows(AuthException.class, () -> client("key123", REDIRECT, "s").getProfile("old-code"));

        assertEquals(ErrorCode.KAKAO_LOGIN_FAILED, e.getErrorCode());
        server.verify();
    }

    @Test
    void 사용자_정보에_회원번호가_없으면_로그인_실패로_답한다() {
        server.expect(requestTo("https://kauth.kakao.com/oauth/token"))
                .andRespond(withSuccess("{\"access_token\":\"tok\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://kapi.kakao.com/v2/user/me"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertEquals(ErrorCode.KAKAO_LOGIN_FAILED,
                assertThrows(AuthException.class, () -> client("key123", REDIRECT, "s").getProfile("c")).getErrorCode());
    }

    @Test
    void 카카오_전화번호를_국내_형식으로_바꾼다() {
        assertEquals("010-5012-7839", RestKakaoClient.toDomesticNumber("+82 10-5012-7839"));
        assertEquals("010-5012-7839", RestKakaoClient.toDomesticNumber("010-5012-7839"));
        assertNull(RestKakaoClient.toDomesticNumber(null));
    }
}
