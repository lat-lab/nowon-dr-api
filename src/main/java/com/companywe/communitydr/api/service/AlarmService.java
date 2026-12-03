package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.alarm.AlarmSendResult;
import com.companywe.communitydr.api.alarm.AlarmSender;
import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.AlarmHistory;
import com.companywe.communitydr.api.domain.AlarmHistoryDetail;
import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.repository.AlarmHistoryDetailRepository;
import com.companywe.communitydr.api.repository.AlarmHistoryRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** 캠페인 알람: 건물의 승인된 주민 중 알림을 켠 계정에 보내고 발송 이력을 남긴다 (한 세대에 여러 명이면 모두 받는다) */
@Service
@RequiredArgsConstructor
public class AlarmService {
    /** 종료 알림에서 계측값이 모자라 감축량을 아직 알 수 없을 때 넣는 말 */
    static final String NOT_MEASURED = "집계 중";
    /** 알림톡은 빈 값을 보낼 수 없다 */
    private static final String NO_VALUE = "-";
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter EVENT_DATE = DateTimeFormatter.ofPattern("M월 d일(E)", Locale.KOREAN);
    static final String DEFAULT_CANCEL_REASON = "운영 사정";

    private final AlarmSender alarmSender;
    private final UsersRepository usersRepository;
    private final AlarmHistoryRepository alarmHistoryRepository;
    private final AlarmHistoryDetailRepository alarmHistoryDetailRepository;

    @Transactional
    public AlarmHistory send(DrEvent event, String alarmTypeCode) {
        return send(event, alarmTypeCode, null, null);
    }

    /** onlyUsers 는 참여 완료·감축 독려의 대상이고 null 이면 건물의 주민 모두. reduction 은 감축 독려·종료에만 넣는다 */
    @Transactional
    public AlarmHistory send(DrEvent event, String alarmTypeCode, Collection<UUID> onlyUsers, SettlementCalculator.Result reduction) {
        List<Users> targets = usersRepository.findMembersBySite(event.getSite().getSiteUuid()).stream()
                .filter(user -> Boolean.TRUE.equals(user.getNotiUseFlag()))
                .filter(user -> onlyUsers == null || onlyUsers.contains(user.getUserUuid()))
                .toList();

        AlarmSendResult sent = alarmSender.send(alarmTypeCode, parameters(event, alarmTypeCode, reduction), targets);
        List<String> results = sent.results();
        int success = 0, fail = 0;
        for (String result : results) {
            if (CommCd.SendRslt.SUCCESS.equals(result)) success++;
            else if (CommCd.SendRslt.FAIL.equals(result)) fail++;
        }

        AlarmHistory history = alarmHistoryRepository.save(AlarmHistory.builder()
                .event(event)
                .alarmTypeCode(alarmTypeCode)
                .channelCode(alarmSender.channel())
                .sendDateTime(LocalDateTime.now())
                .targetCount(targets.size())
                .successCount(success)
                .failCount(fail)
                .remark(sent.remark())
                .build());

        for (int i = 0; i < targets.size(); i++) {
            alarmHistoryDetailRepository.save(
                    new AlarmHistoryDetail(history.getAlarmId(), targets.get(i).getUserUuid(), results.get(i)));
        }
        return history;
    }

    /**
     * 알림톡 템플릿의 #{이름} 자리에 들어갈 값. 이름은 등록한 템플릿의 변수 이름과 글자까지 같아야 한다.
     * 단위(kW, %)는 템플릿 본문에 있으므로 숫자만 넣는다. 감축결과는 본문에 단위가 없어 "0.3 kW" 로 넣는다.
     */
    static Map<String, String> parameters(DrEvent event, String alarmTypeCode, SettlementCalculator.Result reduction) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("건물명", event.getSite().getSiteName());
        values.put("캠페인일자", event.getEventStartDateTime().format(EVENT_DATE));
        values.put("시작시각", event.getEventStartDateTime().format(HH_MM));
        values.put("종료시각", event.getEventEndDateTime().format(HH_MM));
        boolean measured = reduction != null && reduction.measured();
        switch (alarmTypeCode) {
            case CommCd.AlarmTyp.PLANNED, CommCd.AlarmTyp.START -> {
                values.put("목표감축량", number(event.getTargetReductionKw()));
                values.put("참여마감시각", event.getJoinCloseDateTime().format(HH_MM));
            }
            case CommCd.AlarmTyp.JOIN -> values.put("목표감축량", number(event.getTargetReductionKw()));
            case CommCd.AlarmTyp.URGE -> {
                values.put("목표감축량", number(event.getTargetReductionKw()));
                values.put("감축량", measured ? number(reduction.reductionKw()) : NO_VALUE);
            }
            case CommCd.AlarmTyp.END -> {
                values.put("감축결과", measured ? number(reduction.reductionKw()) + " kW" : NOT_MEASURED);
                values.put("감축률", measured ? reductionRate(reduction) : NO_VALUE);
            }
            case CommCd.AlarmTyp.CANCEL -> {
                String reason = event.getCancelReason() == null ? "" : event.getCancelReason().trim();
                values.put("취소사유", reason.isEmpty() ? DEFAULT_CANCEL_REASON : reason);
            }
            default -> { }
        }
        return values;
    }

    /** 감축률(%) = 감축량 ÷ 기준수요. 소수 첫째 자리 */
    private static String reductionRate(SettlementCalculator.Result reduction) {
        if (reduction.baselineKw() <= 0) return "0";
        return plain(reduction.reductionKw() / reduction.baselineKw() * 100, 1);
    }

    /** 소수 둘째 자리. 끝의 0 은 뺀다 (0.30 → 0.3, 40.0 → 40) */
    private static String number(Double value) {
        return value == null ? NO_VALUE : plain(value, 2);
    }

    private static String plain(double value, int scale) {
        BigDecimal rounded = BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP);
        return rounded.signum() == 0 ? "0" : rounded.stripTrailingZeros().toPlainString();
    }
}
