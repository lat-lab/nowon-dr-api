package com.companywe.communitydr.api.meter;

import java.util.Map;

/** 받은 원본(JSON)에서 필요한 숫자를 꺼낸다. 계측 API 의 응답 모양이 바뀌면 이 구현만 바꾼다 */
public interface MeterDataParser {

    ParsedReading parse(String deviceTypeCode, Map<String, Object> data);
}
