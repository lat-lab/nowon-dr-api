package com.companywe.communitydr.api.service;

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

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 캠페인 알람: 가입 세대 중 알림을 켠 계정에 보내고 발송 이력을 남긴다.
 * 발송 업체가 연결되기 전에는 "미발송"으로 기록된다.
 */
@Service
@RequiredArgsConstructor
public class AlarmService {
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final AlarmSender alarmSender;
    private final UsersRepository usersRepository;
    private final AlarmHistoryRepository alarmHistoryRepository;
    private final AlarmHistoryDetailRepository alarmHistoryDetailRepository;

    @Transactional
    public AlarmHistory send(DrEvent event, String alarmTypeCode) {
        List<Users> targets = usersRepository.findMembersBySite(event.getSite().getSiteUuid()).stream()
                .filter(user -> Boolean.TRUE.equals(user.getNotiUseFlag()))
                .toList();

        String message = message(event, alarmTypeCode);
        int success = 0, fail = 0, notSent = 0;
        List<String> results = new ArrayList<>();
        for (Users user : targets) {
            String result = alarmSender.send(user, alarmTypeCode, message);
            results.add(result);
            if (CommCd.SendRslt.SUCCESS.equals(result)) success++;
            else if (CommCd.SendRslt.FAIL.equals(result)) fail++;
            else notSent++;
        }

        AlarmHistory history = alarmHistoryRepository.save(AlarmHistory.builder()
                .event(event)
                .alarmTypeCode(alarmTypeCode)
                .channelCode(alarmSender.channel())
                .sendDateTime(LocalDateTime.now())
                .targetCount(targets.size())
                .successCount(success)
                .failCount(fail)
                .remark(notSent > 0 ? "발송 업체 연결 전 (미발송 " + notSent + "건)" : null)
                .build());

        for (int i = 0; i < targets.size(); i++) {
            alarmHistoryDetailRepository.save(
                    new AlarmHistoryDetail(history.getAlarmId(), targets.get(i).getUserUuid(), results.get(i)));
        }
        return history;
    }

    private static String message(DrEvent event, String alarmTypeCode) {
        String time = event.getEventStartDateTime().format(HH_MM) + "~" + event.getEventEndDateTime().format(HH_MM);
        return switch (alarmTypeCode) {
            case CommCd.AlarmTyp.PLANNED -> "[Community DR] 절전 캠페인이 예정되어 있습니다. " + time;
            case CommCd.AlarmTyp.START -> "[Community DR] 절전 캠페인이 시작되었습니다. " + time;
            case CommCd.AlarmTyp.END -> "[Community DR] 절전 캠페인이 종료되었습니다. " + time;
            case CommCd.AlarmTyp.CANCEL -> "[Community DR] 절전 캠페인이 취소되었습니다. " + time;
            default -> "[Community DR] 절전 캠페인 안내 " + time;
        };
    }
}
