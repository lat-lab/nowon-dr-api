package com.companywe.communitydr.api.meter;

import java.time.LocalDateTime;
import java.util.List;

/** 계측값을 가져오는 연결 지점. 구현은 나오디지탈 iMeter API 를 부르는 {@link NaoMeterClient} 하나다 */
public interface MeterClient {
    /** 나오 API 는 24시간을 넘기면 400 을 준다 */
    int MAX_RANGE_MINUTES = 1440;

    boolean isEnabled();

    List<String> fetchMeterNos();

    /**
     * from ~ to (둘 다 포함, 분 단위, 한국 시간) 사이 1분 값을 시각 순서로 돌려준다. 지난 시각의 값도 주므로 빠진 구간도 이 호출로 다시 받는다.
     * 한 번에 {@link #MAX_RANGE_MINUTES} 분까지만 요청한다 (from 00:00 이면 to 는 23:59 까지).
     */
    List<RawReading> fetch(String meterNo, LocalDateTime from, LocalDateTime to);
}
