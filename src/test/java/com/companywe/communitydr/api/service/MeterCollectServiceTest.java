package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Meter;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.meter.MeterClient;
import com.companywe.communitydr.api.meter.MeterDataParser;
import com.companywe.communitydr.api.meter.MeterDevice;
import com.companywe.communitydr.api.meter.RawReading;
import com.companywe.communitydr.api.repository.MeterRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import com.companywe.communitydr.api.repository.SiteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MeterCollectServiceTest {
    private static final String METER_NO = "ND0000000000001";
    private static final MeterDevice METER = new MeterDevice(1L, METER_NO);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 23, 9, 0, 30);

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final MeterClient meterClient = mock(MeterClient.class);
    private final MeterDataParser meterDataParser = mock(MeterDataParser.class);
    private final MeterRepository meterRepository = mock(MeterRepository.class);
    private final SiteRepository siteRepository = mock(SiteRepository.class);
    private final SiteDrConfigRepository siteDrConfigRepository = mock(SiteDrConfigRepository.class);
    private MeterCollectService service;

    @BeforeEach
    void setUp() {
        service = new MeterCollectService(jdbcTemplate, meterClient, meterDataParser, meterRepository, siteRepository,
                siteDrConfigRepository, new TransactionTemplate(mock(PlatformTransactionManager.class)));
        ReflectionTestUtils.setField(service, "initialLookbackMinutes", 60);
        ReflectionTestUtils.setField(service, "maxCatchupMinutes", 1440);
        when(meterClient.isEnabled()).thenReturn(true);
        when(meterDataParser.parseDemandKw(any())).thenReturn(0.096);
    }

    @SuppressWarnings("unchecked")
    private void lastReceivedAt(LocalDateTime time) {
        when(jdbcTemplate.query(contains("last_data_at FROM dr_meter"), any(RowMapper.class), eq(1L)))
                .thenReturn(Collections.singletonList(time == null ? null : Timestamp.valueOf(time)));
    }

    private static List<RawReading> readings(LocalDateTime from, int count) {
        return IntStream.range(0, count).mapToObj(i -> reading(from.plusMinutes(i))).toList();
    }

    private static RawReading reading(LocalDateTime time) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("dc_src", METER_NO);
        data.put("data_type", 1);
        data.put("data_time", time.toString().replace('T', ' '));
        data.put("data_value", 0.096);
        return new RawReading(time, data);
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> insertedRows(String table) {
        ArgumentCaptor<List<Object[]>> rows = ArgumentCaptor.forClass(List.class);
        verify(jdbcTemplate).batchUpdate(contains("INSERT INTO " + table), rows.capture());
        return rows.getValue();
    }

    @Test
    void 마지막으로_받은_시각_다음_분부터_지금까지_받는다() {
        lastReceivedAt(LocalDateTime.of(2026, 11, 23, 8, 57));
        LocalDateTime from = LocalDateTime.of(2026, 11, 23, 8, 58);
        LocalDateTime to = LocalDateTime.of(2026, 11, 23, 9, 0);
        when(meterClient.fetch(METER_NO, from, to)).thenReturn(readings(from, 3));

        assertEquals(3, service.collect(METER, NOW));
    }

    @Test
    void 받은_값을_원본과_1분_값에_넣고_마지막_수신_시각을_올린다() {
        lastReceivedAt(LocalDateTime.of(2026, 11, 23, 8, 54));
        LocalDateTime from = LocalDateTime.of(2026, 11, 23, 8, 55);
        when(meterClient.fetch(METER_NO, from, LocalDateTime.of(2026, 11, 23, 9, 0))).thenReturn(readings(from, 5));

        assertEquals(5, service.collect(METER, NOW));

        List<Object[]> raw = insertedRows("dr_meter_raw");
        assertEquals(5, raw.size());
        assertEquals(METER_NO, raw.get(0)[0]);
        assertEquals(Timestamp.valueOf(from), raw.get(0)[1]);
        assertEquals("{\"dc_src\":\"ND0000000000001\",\"data_type\":1,\"data_time\":\"2026-11-23 08:55\",\"data_value\":0.096}",
                raw.get(0)[2]);

        List<Object[]> demand = insertedRows("dr_demand_1min");
        assertEquals(5, demand.size());
        assertEquals(1L, demand.get(4)[0]);
        assertEquals(Timestamp.valueOf(LocalDateTime.of(2026, 11, 23, 8, 59)), demand.get(4)[1]);
        assertEquals(0.096, demand.get(4)[2]);

        Timestamp last = Timestamp.valueOf(LocalDateTime.of(2026, 11, 23, 8, 59));
        verify(jdbcTemplate).update(contains("UPDATE dr_meter SET last_data_at"), eq(last), any(), eq(1L), eq(last));
    }

    @Test
    void 받은_적이_없는_계측기는_설정한_시간만큼_앞에서부터_받는다() {
        lastReceivedAt(null);
        when(meterClient.fetch(any(), any(), any())).thenReturn(List.of());

        assertEquals(0, service.collect(METER, NOW));
        verify(meterClient).fetch(METER_NO, LocalDateTime.of(2026, 11, 23, 8, 0), LocalDateTime.of(2026, 11, 23, 9, 0));
    }

    @Test
    void 이미_지금까지_받았으면_요청하지_않는다() {
        lastReceivedAt(LocalDateTime.of(2026, 11, 23, 9, 0));

        assertEquals(0, service.collect(METER, NOW));
        verify(meterClient, never()).fetch(any(), any(), any());
    }

    @Test
    void 접속_정보가_없으면_수집하지_않는다() {
        when(meterClient.isEnabled()).thenReturn(false);
        lastReceivedAt(LocalDateTime.of(2026, 11, 23, 8, 0));

        assertEquals(0, service.collect(METER, NOW));
        assertEquals(0, service.collectRange(METER, LocalDateTime.of(2026, 11, 23, 8, 0), LocalDateTime.of(2026, 11, 23, 8, 5)));
        assertEquals(0, service.registerMeters());
        verify(meterClient, never()).fetch(any(), any(), any());
        verify(meterClient, never()).fetchMeterNos();
    }

    @Test
    void 하루_넘게_밀렸으면_하루치만_받고_다음_실행이_이어서_받는다() {
        lastReceivedAt(LocalDateTime.of(2026, 11, 20, 17, 59));
        LocalDateTime from = LocalDateTime.of(2026, 11, 20, 18, 0);
        LocalDateTime windowTo = LocalDateTime.of(2026, 11, 21, 17, 59);
        when(meterClient.fetch(METER_NO, from, windowTo)).thenReturn(readings(from, 1440));

        assertEquals(1440, service.collect(METER, NOW));
        verify(meterClient, times(1)).fetch(any(), any(), any());
    }

    @Test
    void 계측기가_하루_넘게_꺼져_있어_구간이_비어_있으면_다음_구간으로_넘어가_받는다() {
        lastReceivedAt(LocalDateTime.of(2026, 11, 20, 17, 59));
        LocalDateTime resumed = LocalDateTime.of(2026, 11, 23, 8, 30);
        when(meterClient.fetch(any(), any(), any())).thenAnswer(invocation -> {
            LocalDateTime to = invocation.getArgument(2);
            return to.isBefore(resumed) ? List.of() : readings(resumed, 31);
        });

        assertEquals(31, service.collect(METER, NOW));
        verify(meterClient).fetch(METER_NO, LocalDateTime.of(2026, 11, 20, 18, 0), LocalDateTime.of(2026, 11, 21, 17, 59));
        verify(meterClient).fetch(METER_NO, LocalDateTime.of(2026, 11, 21, 18, 0), LocalDateTime.of(2026, 11, 22, 17, 59));
        verify(meterClient).fetch(METER_NO, LocalDateTime.of(2026, 11, 22, 18, 0), LocalDateTime.of(2026, 11, 23, 9, 0));
    }

    @Test
    void 밀린_구간_전체에_값이_없으면_0건이다() {
        lastReceivedAt(LocalDateTime.of(2026, 11, 20, 17, 59));
        when(meterClient.fetch(any(), any(), any())).thenReturn(List.of());

        assertEquals(0, service.collect(METER, NOW));
        verify(meterClient, times(3)).fetch(any(), any(), any());
        verify(jdbcTemplate, never()).batchUpdate(anyString(), anyList());
    }

    @Test
    void 값이_없던_하루치_구간은_다음_실행에서_다시_요청하지_않는다() {
        lastReceivedAt(LocalDateTime.of(2026, 11, 20, 17, 59));
        when(meterClient.fetch(any(), any(), any())).thenReturn(List.of());

        service.collect(METER, NOW);
        service.collect(METER, NOW.plusMinutes(1));

        // 첫 실행 3번(하루치 둘 + 나머지), 다음 실행은 나머지 구간 1번만
        verify(meterClient, times(4)).fetch(any(), any(), any());
        verify(meterClient).fetch(METER_NO, LocalDateTime.of(2026, 11, 22, 18, 0), LocalDateTime.of(2026, 11, 23, 9, 1));
    }

    @Test
    void 방금_끝난_빈_구간은_값이_늦게_올라올_수_있어_다시_요청한다() {
        // 하루치 구간의 끝(08:59)이 지금(09:00)에서 1시간이 안 지났다
        lastReceivedAt(LocalDateTime.of(2026, 11, 22, 8, 59));
        when(meterClient.fetch(any(), any(), any())).thenReturn(List.of());

        service.collect(METER, NOW);
        service.collect(METER, NOW.plusMinutes(1));

        verify(meterClient, times(2)).fetch(METER_NO, LocalDateTime.of(2026, 11, 22, 9, 0), LocalDateTime.of(2026, 11, 23, 8, 59));
    }

    @Test
    void 건너뛰던_계측기가_다시_값을_올리면_그_값부터_이어_받는다() {
        lastReceivedAt(LocalDateTime.of(2026, 11, 20, 17, 59));
        when(meterClient.fetch(any(), any(), any())).thenReturn(List.of());
        service.collect(METER, NOW);

        LocalDateTime resumed = LocalDateTime.of(2026, 11, 23, 9, 0);
        when(meterClient.fetch(METER_NO, LocalDateTime.of(2026, 11, 22, 18, 0), LocalDateTime.of(2026, 11, 23, 9, 5)))
                .thenReturn(readings(resumed, 5));
        assertEquals(5, service.collect(METER, NOW.plusMinutes(5)));
    }

    @Test
    void 한_번에_받는_구간은_계측_API_한도인_하루를_넘지_않는다() {
        ReflectionTestUtils.setField(service, "maxCatchupMinutes", 10000);
        lastReceivedAt(LocalDateTime.of(2026, 11, 20, 17, 59));
        LocalDateTime from = LocalDateTime.of(2026, 11, 20, 18, 0);
        when(meterClient.fetch(any(), any(), any())).thenReturn(readings(from, 10));

        service.collect(METER, NOW);
        verify(meterClient).fetch(METER_NO, from, LocalDateTime.of(2026, 11, 21, 17, 59));
    }

    @Test
    void 원본은_이미_있는_시각이면_넣지_않는_문장으로_저장한다() {
        LocalDateTime from = LocalDateTime.of(2026, 11, 22, 13, 5);
        LocalDateTime to = LocalDateTime.of(2026, 11, 22, 13, 7);
        when(meterClient.fetch(METER_NO, from, to)).thenReturn(readings(from, 3));

        assertEquals(3, service.collectRange(METER, from, to));

        // 겹치는 시각은 먼저 읽지 않고 DB 가 거른다 (매분 수집과 보충 수집이 동시에 넣어도 한 줄)
        verify(jdbcTemplate, never()).queryForList(contains("FROM dr_meter_raw"), eq(Timestamp.class), any(), any(), any());
        verify(jdbcTemplate).batchUpdate(
                argThat((String sql) -> sql.contains("INSERT INTO dr_meter_raw")
                        && sql.contains("ON CONFLICT (meter_no, \"timestamp\") DO NOTHING")),
                anyList());
        assertEquals(3, insertedRows("dr_meter_raw").size());
        assertEquals(3, insertedRows("dr_demand_1min").size());
    }

    @Test
    void 값을_꺼내지_못한_건은_원본만_남기고_1분_값에_넣지_않는다() {
        LocalDateTime from = LocalDateTime.of(2026, 11, 22, 13, 5);
        LocalDateTime to = LocalDateTime.of(2026, 11, 22, 13, 7);
        List<RawReading> received = readings(from, 3);
        when(meterClient.fetch(METER_NO, from, to)).thenReturn(received);
        when(meterDataParser.parseDemandKw(received.get(1).data())).thenReturn(null);

        assertEquals(2, service.collectRange(METER, from, to));
        assertEquals(3, insertedRows("dr_meter_raw").size());
        assertEquals(2, insertedRows("dr_demand_1min").size());
    }

    @Test
    void 보충_수집에서_다시_요청해도_값이_없으면_아무것도_넣지_않는다() {
        when(meterClient.fetch(any(), any(), any())).thenReturn(List.of());

        assertEquals(0, service.collectRange(METER, LocalDateTime.of(2026, 11, 22, 13, 5), LocalDateTime.of(2026, 11, 22, 13, 7)));
        verify(jdbcTemplate, never()).batchUpdate(anyString(), anyList());
    }

    @Test
    void 계측_API_가_알려_준_장비번호_중_없는_것만_등록하고_건물의_기준_계측기를_채운다() {
        UUID siteUuid = UUID.randomUUID();
        Site site = mock(Site.class);
        when(site.getSiteUuid()).thenReturn(siteUuid);
        SiteDrConfig config = mock(SiteDrConfig.class);
        // 흉내 객체는 Long 을 0 으로 돌려주므로 "기준 계측기가 비어 있음"을 직접 정해 준다
        when(config.getMeterId()).thenReturn(null);
        Meter existing = mock(Meter.class);
        when(existing.getMeterId()).thenReturn(7L);
        Meter registered = mock(Meter.class);
        when(registered.getMeterId()).thenReturn(8L);

        when(meterClient.fetchMeterNos()).thenReturn(List.of("ND0000000000001", "ND0000000000002"));
        when(meterRepository.findByMeterNo("ND0000000000001")).thenReturn(Optional.of(existing));
        when(meterRepository.findByMeterNo("ND0000000000002")).thenReturn(Optional.empty());
        when(siteRepository.findAllDrSites()).thenReturn(List.of(site));
        when(siteDrConfigRepository.findById(siteUuid)).thenReturn(Optional.of(config));
        when(meterRepository.findAllBySite_SiteUuidAndActiveFlagTrue(siteUuid)).thenReturn(List.of(registered, existing));

        assertEquals(1, service.registerMeters());

        ArgumentCaptor<Meter> saved = ArgumentCaptor.forClass(Meter.class);
        verify(meterRepository).save(saved.capture());
        assertEquals("ND0000000000002", saved.getValue().getMeterNo());
        assertSame(site, saved.getValue().getSite());
        assertEquals(true, saved.getValue().getActiveFlag());
        // 가장 먼저 등록된 계측기(번호가 가장 작은 것)로 채운다
        verify(config).updateMeterId(7L);
    }

    @Test
    void 건물의_기준_계측기가_이미_있으면_바꾸지_않는다() {
        UUID siteUuid = UUID.randomUUID();
        Site site = mock(Site.class);
        when(site.getSiteUuid()).thenReturn(siteUuid);
        SiteDrConfig config = mock(SiteDrConfig.class);
        when(config.getMeterId()).thenReturn(3L);

        when(meterClient.fetchMeterNos()).thenReturn(List.of("ND0000000000002"));
        when(meterRepository.findByMeterNo("ND0000000000002")).thenReturn(Optional.empty());
        when(siteRepository.findAllDrSites()).thenReturn(List.of(site));
        when(siteDrConfigRepository.findById(siteUuid)).thenReturn(Optional.of(config));

        assertEquals(1, service.registerMeters());
        verify(config, never()).updateMeterId(any());
    }

    @Test
    void 절전_캠페인을_하는_건물이_한_곳이_아니면_등록하지_않는다() {
        Site first = mock(Site.class);
        Site second = mock(Site.class);
        when(meterClient.fetchMeterNos()).thenReturn(List.of("ND0000000000002"));
        when(meterRepository.findByMeterNo("ND0000000000002")).thenReturn(Optional.empty());
        when(siteRepository.findAllDrSites()).thenReturn(List.of(first, second));

        assertEquals(0, service.registerMeters());
        verify(meterRepository, never()).save(any());

        when(siteRepository.findAllDrSites()).thenReturn(List.of());
        assertEquals(0, service.registerMeters());
        verify(meterRepository, never()).save(any());
    }
}
