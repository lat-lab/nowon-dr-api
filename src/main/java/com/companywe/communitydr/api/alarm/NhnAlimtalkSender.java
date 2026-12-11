package com.companywe.communitydr.api.alarm;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.util.MobileNumberCipher;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * NHN Cloud 알림톡 치환 발송. 문구는 콘솔에 등록한 템플릿에 있고 서버는 템플릿 코드와 #{이름} 값만 보낸다.
 * 키가 하나라도 비어 있으면 "미발송"으로 답한다. 응답의 성공은 "발송 요청을 받았다"는 뜻이다.
 * 문자 대체 발송은 요청에 적지 않는다 (콘솔 설정을 따른다).
 */
@Slf4j
@Component
public class NhnAlimtalkSender implements AlarmSender {
    static final String DEFAULT_API_URL = "https://kakaotalk-bizmessage.api.nhncloudservice.com";
    /** 한 요청에 담을 수 있는 받는 사람 수 */
    static final int MAX_RECIPIENTS = 1000;
    /** dr_alarm.remark 의 길이 */
    private static final int REMARK_MAX = 200;
    private static final Pattern MOBILE = Pattern.compile("^01[0-9]{8,9}$");

    private final RestTemplate restTemplate;
    private final String apiUrl;
    private final String appKey;
    private final String secretKey;
    private final String senderKey;
    private final Map<String, String> templateCodes;

    @Autowired
    public NhnAlimtalkSender(RestTemplateBuilder builder,
                             @Value("${cdr.alimtalk.api-url:" + DEFAULT_API_URL + "}") String apiUrl,
                             @Value("${cdr.alimtalk.app-key:}") String appKey,
                             @Value("${cdr.alimtalk.secret-key:}") String secretKey,
                             @Value("${cdr.alimtalk.sender-key:}") String senderKey,
                             @Value("${cdr.alimtalk.template.planned:CDR_PLANNED2}") String plannedCode,
                             @Value("${cdr.alimtalk.template.start:CDR_START}") String startCode,
                             @Value("${cdr.alimtalk.template.join:CDR_JOIN}") String joinCode,
                             @Value("${cdr.alimtalk.template.urge:CDR_URGE}") String urgeCode,
                             @Value("${cdr.alimtalk.template.end:CDR_END}") String endCode,
                             @Value("${cdr.alimtalk.template.cancel:CDR_CANCEL}") String cancelCode) {
        this(builder.setConnectTimeout(Duration.ofSeconds(3)).setReadTimeout(Duration.ofSeconds(10)).build(),
                apiUrl, appKey, secretKey, senderKey, Map.of(
                        CommCd.AlarmTyp.PLANNED, plannedCode,
                        CommCd.AlarmTyp.START, startCode,
                        CommCd.AlarmTyp.JOIN, joinCode,
                        CommCd.AlarmTyp.URGE, urgeCode,
                        CommCd.AlarmTyp.END, endCode,
                        CommCd.AlarmTyp.CANCEL, cancelCode));
    }

    NhnAlimtalkSender(RestTemplate restTemplate, String apiUrl, String appKey, String secretKey, String senderKey,
                      Map<String, String> templateCodes) {
        this.restTemplate = restTemplate;
        String url = trim(apiUrl);
        this.apiUrl = url.isEmpty() ? DEFAULT_API_URL : url.replaceAll("/+$", "");
        this.appKey = trim(appKey);
        this.secretKey = trim(secretKey);
        this.senderKey = trim(senderKey);
        this.templateCodes = templateCodes;
    }

    @Override
    public String channel() {
        return CommCd.Chnl.KAKAO;
    }

    public boolean isEnabled() {
        return !appKey.isEmpty() && !secretKey.isEmpty() && !senderKey.isEmpty();
    }

    @Override
    public AlarmSendResult send(String alarmTypeCode, Map<String, String> parameters, List<Users> targets) {
        String[] results = new String[targets.size()];
        if (targets.isEmpty()) return new AlarmSendResult(List.of(), null);

        String templateCode = trim(templateCodes.get(alarmTypeCode));
        if (!isEnabled() || templateCode.isEmpty()) {
            Arrays.fill(results, CommCd.SendRslt.NOT_SENT);
            String reason = !isEnabled() ? "알림톡 키 설정 전" : "템플릿 코드 없음";
            return new AlarmSendResult(List.of(results), reason + " (미발송 " + targets.size() + "건)");
        }

        List<Integer> sendable = new ArrayList<>();
        List<String> numbers = new ArrayList<>();
        int badNumber = 0;
        for (int i = 0; i < targets.size(); i++) {
            String number = MobileNumberCipher.normalize(targets.get(i).getMobileNumber());
            if (MOBILE.matcher(number).matches()) {
                sendable.add(i);
                numbers.add(number);
            } else {
                results[i] = CommCd.SendRslt.FAIL;
                badNumber++;
            }
        }

        Map<String, Integer> failures = new LinkedHashMap<>();
        if (badNumber > 0) failures.put("휴대전화 번호 없음", badNumber);
        for (int from = 0; from < sendable.size(); from += MAX_RECIPIENTS) {
            int to = Math.min(from + MAX_RECIPIENTS, sendable.size());
            List<String> chunk = request(templateCode, parameters, numbers.subList(from, to), failures);
            for (int i = from; i < to; i++) {
                results[sendable.get(i)] = chunk.get(i - from);
            }
        }
        return new AlarmSendResult(List.of(results), remark(failures));
    }

    /** 받는 사람 순서대로의 결과를 돌려주고, 실패 사유는 failures 에 더한다 */
    private List<String> request(String templateCode, Map<String, String> parameters, List<String> numbers,
                                 Map<String, Integer> failures) {
        List<Map<String, Object>> recipients = new ArrayList<>();
        for (String number : numbers) {
            Map<String, Object> recipient = new LinkedHashMap<>();
            recipient.put("recipientNo", number);
            recipient.put("templateParameter", parameters);
            recipients.add(recipient);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("senderKey", senderKey);
        body.put("templateCode", templateCode);
        body.put("recipientList", recipients);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType(MediaType.APPLICATION_JSON, StandardCharsets.UTF_8));
        headers.set("X-Secret-Key", secretKey);

        List<String> results = new ArrayList<>();
        String failure;
        try {
            JsonNode response = restTemplate.postForObject(apiUrl + "/alimtalk/v2.3/appkeys/{appKey}/messages",
                    new HttpEntity<>(body, headers), JsonNode.class, appKey);
            JsonNode header = response == null ? null : response.path("header");
            if (header != null && header.path("isSuccessful").asBoolean(false)) {
                // recipientSeq 는 요청에 적은 순서(1부터)다
                String[] each = new String[numbers.size()];
                for (JsonNode item : response.path("message").path("sendResults")) {
                    int seq = item.path("recipientSeq").asInt(0);
                    if (seq < 1 || seq > each.length) continue;
                    if (item.path("resultCode").asInt(-1) == 0) {
                        each[seq - 1] = CommCd.SendRslt.SUCCESS;
                    } else {
                        each[seq - 1] = CommCd.SendRslt.FAIL;
                        failures.merge(reason(item), 1, Integer::sum);
                    }
                }
                for (String result : each) {
                    if (result == null) failures.merge("응답에 결과 없음", 1, Integer::sum);
                    results.add(result == null ? CommCd.SendRslt.FAIL : result);
                }
                log.info("[alimtalk] {} 발송 요청 {}건, 요청 ID {}", templateCode, numbers.size(),
                        response.path("message").path("requestId").asText(""));
                return results;
            }
            failure = header == null ? "응답 없음" : reason(header);
            log.warn("[alimtalk] {} 발송 실패: {}", templateCode, failure);
        } catch (RestClientResponseException e) {
            String error = e.getResponseBodyAsString();
            log.warn("[alimtalk] {} 발송 실패: {} {}", templateCode, e.getStatusCode(), error.length() > 300 ? error.substring(0, 300) : error);
            failure = "HTTP " + e.getStatusCode().value();
        } catch (RestClientException e) {
            log.warn("[alimtalk] {} 발송 실패: {}", templateCode, e.getClass().getSimpleName());
            failure = "NHN Cloud 연결 실패";
        }
        failures.merge(failure, numbers.size(), Integer::sum);
        for (int i = 0; i < numbers.size(); i++) results.add(CommCd.SendRslt.FAIL);
        return results;
    }

    private static String reason(JsonNode node) {
        String message = node.path("resultMessage").asText("").trim();
        return ("[" + node.path("resultCode").asText("?") + "] " + message).trim();
    }

    /** "실패 3건: [-1001] ... 2건, 휴대전화 번호 없음 1건" */
    private static String remark(Map<String, Integer> failures) {
        if (failures.isEmpty()) return null;
        int total = failures.values().stream().mapToInt(Integer::intValue).sum();
        StringBuilder text = new StringBuilder("실패 " + total + "건: ");
        boolean first = true;
        for (Map.Entry<String, Integer> entry : failures.entrySet()) {
            if (!first) text.append(", ");
            text.append(entry.getKey()).append(' ').append(entry.getValue()).append("건");
            first = false;
        }
        return text.length() > REMARK_MAX ? text.substring(0, REMARK_MAX) : text.toString();
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
