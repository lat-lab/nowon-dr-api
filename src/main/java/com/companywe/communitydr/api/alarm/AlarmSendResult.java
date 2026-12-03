package com.companywe.communitydr.api.alarm;

import java.util.List;

/**
 * @param results 받는 사람 순서대로의 결과 (CommCd.SendRslt)
 * @param remark  미발송·실패 사유. 없으면 null
 */
public record AlarmSendResult(List<String> results, String remark) {
}
