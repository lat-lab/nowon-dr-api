package com.companywe.communitydr.api.meter;

import java.time.LocalDateTime;
import java.util.Map;

/** 계측 API 에서 받은 값 한 건. data 는 받은 그대로 raw_hst 에 저장한다 */
public record RawReading(LocalDateTime timestamp, Map<String, Object> data) {
}
