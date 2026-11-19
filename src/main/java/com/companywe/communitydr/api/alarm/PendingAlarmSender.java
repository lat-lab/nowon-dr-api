package com.companywe.communitydr.api.alarm;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.Users;
import org.springframework.stereotype.Component;

/** 발송 업체 연결 전에 쓰는 자리 구현. 실제로 보내지 않고 "미발송"으로 기록되게 한다 */
@Component
public class PendingAlarmSender implements AlarmSender {

    @Override
    public String channel() {
        return CommCd.Chnl.KAKAO;
    }

    @Override
    public String send(Users user, String alarmTypeCode, String message) {
        return CommCd.SendRslt.NOT_SENT;
    }
}
