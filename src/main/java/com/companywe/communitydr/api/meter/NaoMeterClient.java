package com.companywe.communitydr.api.meter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 나오디지탈 iMeter 계측 API. getInfo → 계측기 목록, getData → 1분 값 (날짜는 YYYYMMDDHHMI 한국 시간).
 * 끝 시각은 응답에 포함되고, 값이 없으면 빈 배열, 24시간을 넘기면 400 이 온다.
 * 서비스 ID 나 비밀키가 비어 있으면 수집하지 않는다. 서비스 ID·비밀키·서명은 로그와 오류 문구에 남기지 않는다.
 */
@Slf4j
@Component
public class NaoMeterClient implements MeterClient {
    static final String DEFAULT_API_URL = "https://nao.imeter.kr";
    static final String HEADER_TIMESTAMP = "x-nao-timestamp";
    static final String HEADER_SIGNATURE = "x-nao-signature";

    private static final DateTimeFormatter REQUEST_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmm");
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final int ERROR_TEXT_LENGTH = 300;

    private final RestTemplate restTemplate;
    private final String apiUrl;
    private final String serviceId;
    private final String secretKey;

    @Autowired
    public NaoMeterClient(RestTemplateBuilder builder,
                          @Value("${NAO_API_URL:" + DEFAULT_API_URL + "}") String apiUrl,
                          @Value("${NAO_SERVICE_ID:}") String serviceId,
                          @Value("${NAO_SECRET_KEY:}") String secretKey) {
        // 하루치(1,440건)를 한 번에 받을 때를 생각해 읽기 제한 시간은 넉넉히 둔다
        this(builder.setConnectTimeout(Duration.ofSeconds(5)).setReadTimeout(Duration.ofSeconds(30)).build(),
                apiUrl, serviceId, secretKey);
    }

    NaoMeterClient(RestTemplate restTemplate, String apiUrl, String serviceId, String secretKey) {
        this.restTemplate = restTemplate;
        String url = trim(apiUrl).replaceAll("/+$", "");
        this.apiUrl = url.isEmpty() ? DEFAULT_API_URL : url;
        this.serviceId = trim(serviceId);
        this.secretKey = trim(secretKey);
        if (!isEnabled()) {
            log.warn("[meter] NAO_SERVICE_ID 또는 NAO_SECRET_KEY 가 비어 있어 계측값을 수집하지 않습니다. 값을 넣고 다시 띄우면 수집을 시작합니다.");
        }
    }

    @Override
    public boolean isEnabled() {
        return !serviceId.isEmpty() && !secretKey.isEmpty();
    }

    @Override
    public List<String> fetchMeterNos() {
        if (!isEnabled()) return List.of();
        JsonNode result = post("getInfo", Map.of());
        return toMeterNos(result);
    }

    @Override
    public List<RawReading> fetch(String meterNo, LocalDateTime from, LocalDateTime to) {
        if (!isEnabled()) return List.of();
        LocalDateTime start = from.truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime end = to.truncatedTo(ChronoUnit.MINUTES);
        if (start.isAfter(end)) return List.of();
        // 양 끝을 포함하므로 시작과 끝의 차이는 최대 구간보다 1분 적어야 한다
        if (ChronoUnit.MINUTES.between(start, end) >= MAX_RANGE_MINUTES) {
            throw new IllegalArgumentException("나오 계측 API 는 한 번에 24시간까지만 요청할 수 있습니다.");
        }

        Map<String, String> body = new LinkedHashMap<>();
        body.put("meter_num", meterNo);
        body.put("st_date", start.format(REQUEST_TIME));
        body.put("ed_date", end.format(REQUEST_TIME));
        return toReadings(post("getData", body), meterNo, start, end);
    }

    private JsonNode post(String path, Map<String, String> body) {
        String timestamp = String.valueOf(System.currentTimeMillis());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("application", "json", StandardCharsets.UTF_8));
        headers.set(HEADER_TIMESTAMP, timestamp);
        headers.set(HEADER_SIGNATURE, sign(secretKey, serviceId, timestamp));
        URI uri = UriComponentsBuilder.fromHttpUrl(apiUrl)
                .path("/drms/apiServiceV1/{serviceId}/" + path)
                .buildAndExpand(serviceId)
                .encode()
                .toUri();

        JsonNode response;
        try {
            // 응답의 Content-Type 에 기대지 않으려고 바이트로 받아 직접 JSON 으로 읽는다
            byte[] bytes = restTemplate.exchange(uri, HttpMethod.POST, new HttpEntity<>(body, headers), byte[].class).getBody();
            response = bytes == null || bytes.length == 0 ? null : OBJECT_MAPPER.readTree(bytes);
        } catch (RestClientResponseException e) {
            // 원래 예외에는 서비스 ID 가 든 주소가 있을 수 있어 가린 문구만 넘긴다
            throw new IllegalStateException("나오 계측 API 오류 (" + path + "): HTTP " + e.getStatusCode().value() + " "
                    + mask(e.getResponseBodyAsString(StandardCharsets.UTF_8)));
        } catch (RestClientException e) {
            throw new IllegalStateException("나오 계측 API 요청 실패 (" + path + "): " + mask(e.getMessage()));
        } catch (IOException e) {
            throw new IllegalStateException("나오 계측 API 응답을 읽지 못했습니다 (" + path + ").");
        }

        if (response == null || !response.path("result").isArray() || isFailure(response)) {
            throw new IllegalStateException("나오 계측 API 응답이 예상과 다릅니다 (" + path + "): "
                    + mask(response == null ? "빈 응답" : response.toString()));
        }
        return response.path("result");
    }

    private static boolean isFailure(JsonNode response) {
        JsonNode success = response.path("successYn");
        return success.isBoolean() && !success.asBoolean();
    }

    /** dc_src 가 장비번호이고 "ND…,ND…" 처럼 쉼표로 여러 개일 수 있다 */
    static List<String> toMeterNos(JsonNode result) {
        Set<String> meterNos = new LinkedHashSet<>();
        for (JsonNode row : result) {
            JsonNode source = row.path(NaoMeterDataParser.METER_NO);
            if (source.isMissingNode() || source.isNull()) continue;
            for (String meterNo : source.asText().split(",")) {
                if (!meterNo.isBlank()) meterNos.add(meterNo.trim());
            }
        }
        return new ArrayList<>(meterNos);
    }

    /** 다른 계측기의 값, 시각을 읽지 못한 항목, 요청한 구간 밖의 항목은 버리고, 같은 시각이 두 번 오면 뒤의 것을 쓴다 */
    static List<RawReading> toReadings(JsonNode result, String meterNo, LocalDateTime from, LocalDateTime to) {
        Map<LocalDateTime, RawReading> byTime = new TreeMap<>();
        for (JsonNode item : result) {
            if (!item.isObject()) continue;
            JsonNode source = item.path(NaoMeterDataParser.METER_NO);
            if (!source.isMissingNode() && !source.isNull() && !source.asText().trim().equals(meterNo)) continue;

            JsonNode dataTime = item.path(NaoMeterDataParser.DATA_TIME);
            LocalDateTime time = dataTime.isMissingNode() || dataTime.isNull() ? null : NaoMeterDataParser.parseTime(dataTime.asText());
            if (time == null || time.isBefore(from) || time.isAfter(to)) continue;

            Map<String, Object> data = OBJECT_MAPPER.convertValue(item, new TypeReference<LinkedHashMap<String, Object>>() {});
            byTime.put(time, new RawReading(time, data));
        }
        return new ArrayList<>(byTime.values());
    }

    /** base64(HMAC-SHA256(비밀키, "서비스 ID_timestamp")). 비밀키는 글자 그대로(UTF-8) 쓴다 */
    static String sign(String secretKey, String serviceId, String timestamp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal((serviceId + "_" + timestamp).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("나오 계측 API 서명을 만들지 못했습니다.");
        }
    }

    private String mask(String text) {
        if (text == null) return "";
        String masked = text;
        if (!serviceId.isEmpty()) masked = masked.replace(serviceId, "<serviceID>");
        if (!secretKey.isEmpty()) masked = masked.replace(secretKey, "<secret>");
        return masked.length() > ERROR_TEXT_LENGTH ? masked.substring(0, ERROR_TEXT_LENGTH) : masked;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
