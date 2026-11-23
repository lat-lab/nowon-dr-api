package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.meter.MeterClient;
import com.companywe.communitydr.api.meter.MeterDataParser;
import com.companywe.communitydr.api.meter.MeterDevice;
import com.companywe.communitydr.api.meter.ParsedReading;
import com.companywe.communitydr.api.meter.RawReading;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 계측값 수집: 마지막으로 받은 시각 다음부터 받고, 오래 밀렸으면 하루치씩 나눠 받는다 */
class MeterCollectServiceTest {
    private static final MeterDevice METER = new MeterDevice("METER-001", "METER", "site-1");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 23, 9, 0, 30);

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final MeterClient meterClient = mock(MeterClient.class);
    private final MeterDataParser meterDataParser = mock(MeterDataParser.class);
    private final PartitionService partitionService = mock(PartitionService.class);
    private MeterCollectService service;

    @BeforeEach
    void setUp() {
        service = new MeterCollectService(jdbcTemplate, meterClient, meterDataParser, partitionService);
        ReflectionTestUtils.setField(service, "initialLookbackMinutes", 60);
        ReflectionTestUtils.setField(service, "maxCatchupMinutes", 1440);
        when(meterDataParser.parse(anyString(), any())).thenReturn(new ParsedReading(70.0, null, null));
    }

    private void lastReceivedAt(LocalDateTime time) {
        when(jdbcTemplate.queryForObject(anyString(), eq(Timestamp.class), eq("METER-001")))
                .thenReturn(time == null ? null : Timestamp.valueOf(time));
    }

    private static List<RawReading> readings(LocalDateTime from, int count) {
        return java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> new RawReading(from.plusMinutes(i), Map.<String, Object>of("kw", 70)))
                .toList();
    }

    @Test
    void 마지막으로_받은_시각_다음_분부터_지금까지_받는다() {
        lastReceivedAt(LocalDateTime.of(2026, 11, 23, 8, 57));
        LocalDateTime from = LocalDateTime.of(2026, 11, 23, 8, 58);
        LocalDateTime to = LocalDateTime.of(2026, 11, 23, 9, 0);
        when(meterClient.fetch(METER, from, to)).thenReturn(readings(from, 3));

        assertEquals(3, service.collect(METER, NOW));
    }

    @Test
    void 이미_지금까지_받았으면_요청하지_않는다() {
        lastReceivedAt(LocalDateTime.of(2026, 11, 23, 9, 0));

        assertEquals(0, service.collect(METER, NOW));
        verify(meterClient, never()).fetch(any(), any(), any());
    }

    @Test
    void 하루_넘게_밀렸으면_하루치만_받고_다음_실행이_이어서_받는다() {
        lastReceivedAt(LocalDateTime.of(2026, 11, 20, 17, 59));
        LocalDateTime from = LocalDateTime.of(2026, 11, 20, 18, 0);
        LocalDateTime windowTo = LocalDateTime.of(2026, 11, 21, 17, 59);
        when(meterClient.fetch(METER, from, windowTo)).thenReturn(readings(from, 1440));

        assertEquals(1440, service.collect(METER, NOW));
        verify(meterClient, times(1)).fetch(any(), any(), any());
    }

    @Test
    void 계측기가_하루_넘게_꺼져_있어_구간이_비어_있으면_다음_구간으로_넘어가_받는다() {
        // 금요일 18:00 부터 월요일 08:30 까지 값이 없다 (그 구간의 값은 API 에도 없다)
        lastReceivedAt(LocalDateTime.of(2026, 11, 20, 17, 59));
        LocalDateTime resumed = LocalDateTime.of(2026, 11, 23, 8, 30);
        when(meterClient.fetch(any(), any(), any())).thenAnswer(invocation -> {
            LocalDateTime to = invocation.getArgument(2);
            return to.isBefore(resumed) ? List.of() : readings(resumed, 31);
        });

        // 빈 구간에서 멈추지 않고(예전에는 0 을 돌려주고 같은 구간만 다시 요청했다) 살아난 뒤의 값을 받는다
        assertEquals(31, service.collect(METER, NOW));
        verify(meterClient).fetch(METER, LocalDateTime.of(2026, 11, 20, 18, 0), LocalDateTime.of(2026, 11, 21, 17, 59));
        verify(meterClient).fetch(METER, LocalDateTime.of(2026, 11, 21, 18, 0), LocalDateTime.of(2026, 11, 22, 17, 59));
        verify(meterClient).fetch(METER, LocalDateTime.of(2026, 11, 22, 18, 0), LocalDateTime.of(2026, 11, 23, 9, 0));
    }

    @Test
    void 밀린_구간_전체에_값이_없으면_0건이다() {
        lastReceivedAt(LocalDateTime.of(2026, 11, 20, 17, 59));
        when(meterClient.fetch(any(), any(), any())).thenReturn(List.of());

        assertEquals(0, service.collect(METER, NOW));
        verify(meterClient, times(3)).fetch(any(), any(), any());
    }
}
