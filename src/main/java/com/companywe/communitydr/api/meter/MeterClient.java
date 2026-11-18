package com.companywe.communitydr.api.meter;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 계측값을 가져오는 연결 지점.
 * 지금은 예시 값을 만드는 {@link SampleMeterClient} 가 연결되어 있다.
 * 계측 회사 API 규격을 받으면 이 인터페이스를 구현한 클래스를 추가하고(cdr.meter.client=api),
 * 응답 모양에 맞춘 {@link MeterDataParser} 를 함께 추가한다. 저장·집계·계산·조회는 그대로 쓴다.
 */
public interface MeterClient {

    /**
     * 장치의 from ~ to (둘 다 포함, 분 단위) 사이 계측값을 받아 온다.
     * 계측 API 는 지난 시각의 값도 주므로, 서버가 꺼져 있던 구간도 이 호출로 다시 받는다.
     */
    List<RawReading> fetch(MeterDevice device, LocalDateTime from, LocalDateTime to);
}
