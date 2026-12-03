package com.companywe.communitydr.api.meter;

import java.util.Map;

/** 계측 API 의 응답 모양이 바뀌면 이 구현만 바꾼다 */
public interface MeterDataParser {

    /** 1분 평균 수요전력 (kW). 꺼낼 값이 없으면 null */
    Double parseDemandKw(Map<String, Object> data);
}
