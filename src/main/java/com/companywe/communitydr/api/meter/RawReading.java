package com.companywe.communitydr.api.meter;

import java.time.LocalDateTime;
import java.util.Map;

/** timestamp 는 구간 시작 시각(한국 시간), data 는 받은 항목 그대로이며 dr_meter_raw.contents 에 저장한다 */
public record RawReading(LocalDateTime timestamp, Map<String, Object> data) {
}
