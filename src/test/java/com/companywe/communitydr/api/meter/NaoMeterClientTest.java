package com.companywe.communitydr.api.meter;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.RequestMatcher;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class NaoMeterClientTest {
    private static final String API_URL = "https://nao.test";
    // 샘플 코드에 있는 모양의 값 (실제 키가 아니다)
    private static final String SERVICE_ID = "000100010001:tester";
    private static final String SECRET_KEY = "0001000100010001000100010001000100010001000100010001000100010001";
    private static final String METER_NO = "ND0000000000001";
    private static final String DATA_URL = API_URL + "/drms/apiServiceV1/" + SERVICE_ID + "/getData";
    private static final String INFO_URL = API_URL + "/drms/apiServiceV1/" + SERVICE_ID + "/getInfo";

    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

    private NaoMeterClient client() {
        return new NaoMeterClient(restTemplate, API_URL, SERVICE_ID, SECRET_KEY);
    }

    private static RequestMatcher signed() {
        return request -> {
            String timestamp = request.getHeaders().getFirst("x-nao-timestamp");
            assertNotNull(timestamp);
            assertTrue(timestamp.matches("\\d{13}"), "timestamp 는 밀리초다");
            assertEquals(NaoMeterClient.sign(SECRET_KEY, SERVICE_ID, timestamp), request.getHeaders().getFirst("x-nao-signature"));
        };
    }

    @Test
    void 서명은_서비스ID_와_timestamp_를_비밀키로_HMAC_SHA256_한_base64_다() {
        // node: crypto.createHmac("sha256", secretKey).update(serviceID + "_" + timestamp).digest("base64") 로 만든 값
        assertEquals("5/95bENJ672CTsLhyDysUmW+yuNiYCuyl+DjN3bJgEw=",
                NaoMeterClient.sign(SECRET_KEY, SERVICE_ID, "1764550800000"));
    }

    @Test
    void 서비스ID_나_비밀키가_비어_있으면_요청하지_않는다() {
        NaoMeterClient noId = new NaoMeterClient(restTemplate, API_URL, " ", SECRET_KEY);
        NaoMeterClient noKey = new NaoMeterClient(restTemplate, API_URL, SERVICE_ID, null);

        assertFalse(noId.isEnabled());
        assertFalse(noKey.isEnabled());
        assertTrue(noId.fetchMeterNos().isEmpty());
        assertTrue(noKey.fetch(METER_NO, LocalDateTime.of(2026, 11, 28, 13, 0), LocalDateTime.of(2026, 11, 28, 13, 5)).isEmpty());
        server.verify();
        assertTrue(client().isEnabled());
    }

    @Test
    void 계측기_목록을_받는다_장비번호가_쉼표로_여러_개일_수_있다() {
        server.expect(requestTo(INFO_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(signed())
                .andRespond(withSuccess("""
                        {"successYn": true, "result": [
                          {"user_group_nm": "가나다", "contract_nm": "라마바", "dc_src": "ND0000000000001, ND0000000000002"},
                          {"user_group_nm": "가나다", "contract_nm": "사아자", "dc_src": "ND0000000000001"},
                          {"user_group_nm": "가나다", "contract_nm": "차카타", "dc_src": null}]}
                        """, MediaType.APPLICATION_JSON));

        assertEquals(List.of("ND0000000000001", "ND0000000000002"), client().fetchMeterNos());
        server.verify();
    }

    @Test
    void 구간을_한국_시간_YYYYMMDDHHMI_로_요청하고_1분_값을_시각_순서로_돌려준다() {
        server.expect(requestTo(DATA_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(signed())
                .andExpect(content().json("""
                        {"meter_num": "ND0000000000001", "st_date": "202611281300", "ed_date": "202611281304"}
                        """))
                .andRespond(withSuccess("""
                        {"successYn": true, "result": [
                          {"dc_src": "ND0000000000001", "data_type": 1, "data_time": "2026-11-28 13:01", "data_value": 0.144},
                          {"dc_src": "ND0000000000001", "data_type": 1, "data_time": "2026-11-28 13:00", "data_value": 0.096},
                          {"dc_src": "ND0000000000001", "data_type": 1, "data_time": "2026-11-28 13:04", "data_value": 0},
                          {"dc_src": "ND0000000000001", "data_type": 1, "data_time": "2026-11-28 13:02", "data_value": null}]}
                        """, MediaType.APPLICATION_JSON));

        List<RawReading> readings = client().fetch(METER_NO,
                LocalDateTime.of(2026, 11, 28, 13, 0, 30), LocalDateTime.of(2026, 11, 28, 13, 4, 59));

        server.verify();
        assertEquals(List.of(LocalDateTime.of(2026, 11, 28, 13, 0), LocalDateTime.of(2026, 11, 28, 13, 1),
                        LocalDateTime.of(2026, 11, 28, 13, 2), LocalDateTime.of(2026, 11, 28, 13, 4)),
                readings.stream().map(RawReading::timestamp).toList());

        NaoMeterDataParser parser = new NaoMeterDataParser();
        assertEquals("ND0000000000001", readings.get(0).data().get("dc_src"));
        assertEquals("2026-11-28 13:00", readings.get(0).data().get("data_time"));
        assertEquals(0.096, parser.parseDemandKw(readings.get(0).data()));
        assertEquals(0.144, parser.parseDemandKw(readings.get(1).data()));
        assertNull(parser.parseDemandKw(readings.get(2).data()));
        assertEquals(0.0, parser.parseDemandKw(readings.get(3).data()));
    }

    @Test
    void 다른_계측기의_값과_읽지_못한_시각과_구간_밖의_값은_버리고_같은_시각은_뒤의_것을_쓴다() {
        server.expect(requestTo(DATA_URL))
                .andRespond(withSuccess("""
                        {"successYn": true, "result": [
                          {"dc_src": "ND0000000000001", "data_type": 1, "data_time": "2026-11-28 13:00", "data_value": 1.0},
                          {"dc_src": "ND0000000000001", "data_type": 1, "data_time": "2026-11-28 13:00", "data_value": 2.0},
                          {"dc_src": "ND0000000000009", "data_type": 1, "data_time": "2026-11-28 13:01", "data_value": 9.0},
                          {"dc_src": "ND0000000000001", "data_type": 1, "data_time": "모름", "data_value": 9.0},
                          {"dc_src": "ND0000000000001", "data_type": 1, "data_time": "2026-11-28 14:00", "data_value": 9.0}]}
                        """, MediaType.APPLICATION_JSON));

        List<RawReading> readings = client().fetch(METER_NO,
                LocalDateTime.of(2026, 11, 28, 13, 0), LocalDateTime.of(2026, 11, 28, 13, 4));

        assertEquals(1, readings.size());
        assertEquals(LocalDateTime.of(2026, 11, 28, 13, 0), readings.get(0).timestamp());
        assertEquals(2.0, readings.get(0).data().get("data_value"));
    }

    @Test
    void 값이_없으면_빈_목록이다() {
        server.expect(requestTo(DATA_URL))
                .andRespond(withSuccess("{\"successYn\": true, \"result\": []}", MediaType.APPLICATION_JSON));

        assertTrue(client().fetch(METER_NO, LocalDateTime.of(2026, 11, 28, 13, 0), LocalDateTime.of(2026, 11, 28, 13, 4)).isEmpty());
        server.verify();
    }

    @Test
    void 하루를_넘는_구간은_요청하지_않는다() {
        LocalDateTime from = LocalDateTime.of(2026, 11, 27, 0, 0);

        // 양 끝을 포함하므로 00:00 ~ 다음 날 00:00 은 1441분이다
        assertThrows(IllegalArgumentException.class, () -> client().fetch(METER_NO, from, from.plusMinutes(1440)));
        server.verify();
    }

    @Test
    void 양_끝을_포함해_하루치까지는_요청한다() {
        LocalDateTime from = LocalDateTime.of(2026, 11, 27, 0, 0);
        server.expect(requestTo(DATA_URL))
                .andRespond(withSuccess("{\"successYn\": true, \"result\": []}", MediaType.APPLICATION_JSON));

        assertTrue(client().fetch(METER_NO, from, from.plusMinutes(1439)).isEmpty());
        server.verify();
    }

    @Test
    void 오류_응답은_상태와_본문을_담아_실패로_알린다() {
        server.expect(requestTo(DATA_URL))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("bad parameter(Date range)"));

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> client().fetch(METER_NO, LocalDateTime.of(2026, 11, 28, 13, 0), LocalDateTime.of(2026, 11, 28, 13, 4)));

        assertTrue(e.getMessage().contains("400"));
        assertTrue(e.getMessage().contains("bad parameter(Date range)"));
    }

    @Test
    void 성공이_아니라고_답하면_실패로_알린다() {
        server.expect(requestTo(INFO_URL))
                .andRespond(withSuccess("{\"successYn\": false, \"result\": []}", MediaType.APPLICATION_JSON));
        assertThrows(IllegalStateException.class, () -> client().fetchMeterNos());

        server.reset();
        server.expect(requestTo(INFO_URL))
                .andRespond(withSuccess("{\"message\": \"no result\"}", MediaType.APPLICATION_JSON));
        assertThrows(IllegalStateException.class, () -> client().fetchMeterNos());
    }

    @Test
    void 실패_문구에_서비스ID_와_비밀키를_남기지_않는다() {
        // 연결 실패 문구에는 요청 주소(서비스 ID 가 들어 있다)가 붙는다
        server.expect(requestTo(DATA_URL)).andRespond(withException(new IOException("connect timed out")));
        IllegalStateException network = assertThrows(IllegalStateException.class,
                () -> client().fetch(METER_NO, LocalDateTime.of(2026, 11, 28, 13, 0), LocalDateTime.of(2026, 11, 28, 13, 4)));
        assertFalse(network.getMessage().contains(SERVICE_ID));
        assertNull(network.getCause());

        server.reset();
        server.expect(requestTo(DATA_URL))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("invalid " + SERVICE_ID + " / " + SECRET_KEY));
        IllegalStateException unauthorized = assertThrows(IllegalStateException.class,
                () -> client().fetch(METER_NO, LocalDateTime.of(2026, 11, 28, 13, 0), LocalDateTime.of(2026, 11, 28, 13, 4)));
        assertFalse(unauthorized.getMessage().contains(SERVICE_ID));
        assertFalse(unauthorized.getMessage().contains(SECRET_KEY));
    }
}
