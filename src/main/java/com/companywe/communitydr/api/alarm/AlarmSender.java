package com.companywe.communitydr.api.alarm;

import com.companywe.communitydr.api.domain.Users;

/**
 * 카카오톡·문자 발송 연결 지점.
 * 지금은 발송 업체가 정해지지 않아 {@link PendingAlarmSender} 가 "미발송"으로 답한다.
 * 업체가 정해지면 이 인터페이스를 구현한 클래스를 추가한다. 발송 이력을 남기는 쪽(AlarmService)은 그대로 쓴다.
 */
public interface AlarmSender {

    /** 발송 채널 (CommCd.Chnl) */
    String channel();

    /** @return 발송 결과 (CommCd.SendRslt) */
    String send(Users user, String alarmTypeCode, String message);
}
