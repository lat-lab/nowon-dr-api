package com.companywe.communitydr.api.alarm;

import com.companywe.communitydr.api.domain.Users;

import java.util.List;
import java.util.Map;

/** 카카오톡·문자 발송 연결 지점. 실제 발송은 {@link NhnAlimtalkSender} 가 한다 */
public interface AlarmSender {

    /** CommCd.Chnl */
    String channel();

    /**
     * 실패해도 예외를 던지지 않고 결과로 돌려준다 (알림 실패로 캠페인 발령·시작·종료가 되돌려지면 안 된다).
     * alarmTypeCode 는 CommCd.AlarmTyp, parameters 는 템플릿의 #{이름} 자리에 들어갈 값
     */
    AlarmSendResult send(String alarmTypeCode, Map<String, String> parameters, List<Users> targets);
}
