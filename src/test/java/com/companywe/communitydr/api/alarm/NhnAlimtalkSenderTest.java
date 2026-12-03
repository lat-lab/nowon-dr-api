package com.companywe.communitydr.api.alarm;

import com.companywe.communitydr.api.domain.Users;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class NhnAlimtalkSenderTest {
    private static final String URL = "https://alimtalk.test/alimtalk/v2.3/appkeys/app-1/messages";
    private static final Map<String, String> CODES = Map.of(
            "PLANNED", "CDR_PLANNED", "START", "CDR_START", "JOIN", "CDR_JOIN", "URGE", "CDR_URGE", "END", "CDR_END", "CANCEL", "CDR_CANCEL");

    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

    private NhnAlimtalkSender sender(String appKey, String secretKey, String senderKey) {
        return new NhnAlimtalkSender(restTemplate, "https://alimtalk.test/", appKey, secretKey, senderKey, CODES);
    }

    private NhnAlimtalkSender sender() {
        return sender("app-1", "secret-1", "sender-1");
    }

    private static Users user(String mobileNumber) {
        Users user = mock(Users.class);
        when(user.getMobileNumber()).thenReturn(mobileNumber);
        return user;
    }

    private static Map<String, String> parameters() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("건물명", "노원 에너지제로주택");
        values.put("시작시각", "13:00");
        return values;
    }

    @Test
    void 키가_하나라도_비어_있으면_보내지_않고_미발송으로_답한다() {
        for (NhnAlimtalkSender sender : List.of(sender("", "s", "k"), sender("a", " ", "k"), sender("a", "s", null))) {
            assertFalse(sender.isEnabled());
            AlarmSendResult result = sender.send("PLANNED", parameters(), List.of(user("010-1234-5678"), user("010-2222-3333")));

            assertEquals(List.of("NOT_SENT", "NOT_SENT"), result.results());
            assertEquals("알림톡 키 설정 전 (미발송 2건)", result.remark());
        }
        server.verify();
    }

    @Test
    void 받는_사람이_없으면_요청하지_않는다() {
        AlarmSendResult result = sender().send("PLANNED", parameters(), List.of());

        assertTrue(result.results().isEmpty());
        assertNull(result.remark());
        server.verify();
    }

    @Test
    void 템플릿_코드와_변수_값을_받는_사람마다_담아_보낸다() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Secret-Key", "secret-1"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {"senderKey": "sender-1", "templateCode": "CDR_START",
                         "recipientList": [
                           {"recipientNo": "01012345678", "templateParameter": {"건물명": "노원 에너지제로주택", "시작시각": "13:00"}},
                           {"recipientNo": "01022223333", "templateParameter": {"건물명": "노원 에너지제로주택", "시작시각": "13:00"}}]}
                        """, true))
                .andRespond(withSuccess("""
                        {"header": {"resultCode": 0, "resultMessage": "success", "isSuccessful": true},
                         "message": {"requestId": "20261202100630ReZQ6KZzAH0", "sendResults": [
                           {"recipientSeq": 1, "recipientNo": "01012345678", "resultCode": 0, "resultMessage": "success"},
                           {"recipientSeq": 2, "recipientNo": "01022223333", "resultCode": 0, "resultMessage": "success"}]}}
                        """, MediaType.APPLICATION_JSON));

        AlarmSendResult result = sender().send("START", parameters(), List.of(user("010-1234-5678"), user("+82 10-2222-3333")));

        server.verify();
        assertEquals(List.of("SUCCESS", "SUCCESS"), result.results());
        assertNull(result.remark());
    }

    @Test
    void 받는_사람별_결과가_실패면_그_사람만_실패로_남기고_사유를_적는다() {
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                {"header": {"resultCode": 0, "resultMessage": "success", "isSuccessful": true},
                 "message": {"requestId": "r1", "sendResults": [
                   {"recipientSeq": 2, "recipientNo": "01022223333", "resultCode": -1012, "resultMessage": "Invalid recipient number"},
                   {"recipientSeq": 1, "recipientNo": "01012345678", "resultCode": 0, "resultMessage": "success"}]}}
                """, MediaType.APPLICATION_JSON));

        AlarmSendResult result = sender().send("PLANNED", parameters(),
                List.of(user("010-1234-5678"), user("010-2222-3333"), user("010-4444-5555")));

        assertEquals(List.of("SUCCESS", "FAIL", "FAIL"), result.results());
        assertEquals("실패 2건: [-1012] Invalid recipient number 1건, 응답에 결과 없음 1건", result.remark());
    }

    @Test
    void 요청이_거절되면_모두_실패로_남긴다() {
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                {"header": {"resultCode": -1006, "resultMessage": "템플릿이 승인되지 않았습니다.", "isSuccessful": false}}
                """, MediaType.APPLICATION_JSON));

        AlarmSendResult result = sender().send("CANCEL", parameters(), List.of(user("010-1234-5678"), user("010-2222-3333")));

        assertEquals(List.of("FAIL", "FAIL"), result.results());
        assertEquals("실패 2건: [-1006] 템플릿이 승인되지 않았습니다. 2건", result.remark());
    }

    @Test
    void 서버_오류나_연결_실패도_예외_없이_실패로_남긴다() {
        server.expect(requestTo(URL)).andRespond(withServerError());
        AlarmSendResult result = sender().send("END", parameters(), List.of(user("010-1234-5678")));
        assertEquals(List.of("FAIL"), result.results());
        assertEquals("실패 1건: HTTP 500 1건", result.remark());

        server.reset();
        server.expect(requestTo(URL)).andRespond(request -> {
            throw new java.net.SocketTimeoutException("timeout");
        });
        result = sender().send("END", parameters(), List.of(user("010-1234-5678")));
        assertEquals(List.of("FAIL"), result.results());
        assertEquals("실패 1건: NHN Cloud 연결 실패 1건", result.remark());
    }

    @Test
    void 휴대전화_번호가_아니면_요청에_넣지_않고_실패로_남긴다() {
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.recipientList.length()").value(1))
                .andExpect(jsonPath("$.recipientList[0].recipientNo").value("01022223333"))
                .andRespond(withSuccess("""
                        {"header": {"resultCode": 0, "resultMessage": "success", "isSuccessful": true},
                         "message": {"requestId": "r1", "sendResults": [{"recipientSeq": 1, "resultCode": 0, "resultMessage": "success"}]}}
                        """, MediaType.APPLICATION_JSON));

        AlarmSendResult result = sender().send("PLANNED", parameters(),
                List.of(user(null), user("010-2222-3333"), user("02-123-4567")));

        server.verify();
        assertEquals(List.of("FAIL", "SUCCESS", "FAIL"), result.results());
        assertEquals("실패 2건: 휴대전화 번호 없음 2건", result.remark());
    }

    @Test
    void 번호가_모두_잘못되면_요청하지_않는다() {
        AlarmSendResult result = sender().send("PLANNED", parameters(), List.of(user(""), user("1234")));

        server.verify();
        assertEquals(List.of("FAIL", "FAIL"), result.results());
    }

    @Test
    void 천_명이_넘으면_나누어_보낸다() {
        String ok = "{\"header\": {\"resultCode\": 0, \"resultMessage\": \"success\", \"isSuccessful\": true}, \"message\": {\"requestId\": \"r\", \"sendResults\": [%s]}}";
        StringBuilder first = new StringBuilder();
        for (int seq = 1; seq <= 1000; seq++) {
            first.append(seq > 1 ? "," : "").append("{\"recipientSeq\": ").append(seq).append(", \"resultCode\": 0}");
        }
        server.expect(ExpectedCount.once(), requestTo(URL))
                .andExpect(jsonPath("$.recipientList.length()").value(1000))
                .andRespond(withSuccess(ok.formatted(first), MediaType.APPLICATION_JSON));
        server.expect(ExpectedCount.once(), requestTo(URL))
                .andExpect(jsonPath("$.recipientList.length()").value(2))
                .andExpect(jsonPath("$.recipientList[1].recipientNo").value("01000001001"))
                .andRespond(withSuccess(ok.formatted("{\"recipientSeq\": 1, \"resultCode\": 0}, {\"recipientSeq\": 2, \"resultCode\": -1}"),
                        MediaType.APPLICATION_JSON));

        List<Users> targets = new ArrayList<>();
        for (int i = 0; i < 1002; i++) targets.add(user("0100000%04d".formatted(i)));
        AlarmSendResult result = sender().send("PLANNED", parameters(), targets);

        server.verify();
        assertEquals(1002, result.results().size());
        assertEquals(1001, result.results().stream().filter("SUCCESS"::equals).count());
        assertEquals("FAIL", result.results().get(1001));
    }
}
