package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.service.DemandCalculator.Peak;
import com.companywe.communitydr.api.service.DemandCalculator.Value;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PowerAggregateServiceTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private PowerAggregateService service;

    @BeforeEach
    void setUp() {
        service = new PowerAggregateService(jdbcTemplate);
        when(jdbcTemplate.queryForList(anyString(), eq(Long.class))).thenReturn(List.of(1L));
    }

    private static LocalDateTime at(int hour, int minute) {
        return TODAY.atTime(hour, minute);
    }

    private static Timestamp ts(int hour, int minute) {
        return Timestamp.valueOf(at(hour, minute));
    }

    private static List<Value> values(int hour, int minute, int stepMinutes, double... kws) {
        List<Value> values = new ArrayList<>();
        for (int i = 0; i < kws.length; i++) {
            values.add(new Value(at(hour, minute).plusMinutes((long) stepMinutes * i), kws[i]));
        }
        return values;
    }

    private void lastMadeAt(String table, Timestamp time) {
        when(jdbcTemplate.queryForObject(contains("max(start_at) FROM " + table), eq(Timestamp.class), eq(1L))).thenReturn(time);
    }

    /** 구간과 상관없이 같은 값을 돌려준다 */
    @SuppressWarnings("unchecked")
    private void stored(String table, List<Value> values) {
        when(jdbcTemplate.query(contains("value_kw FROM " + table), any(RowMapper.class), any(), any(), any())).thenReturn(values);
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> upsertedRows(String table) {
        ArgumentCaptor<List<Object[]>> rows = ArgumentCaptor.forClass(List.class);
        verify(jdbcTemplate).batchUpdate(contains("INSERT INTO " + table), rows.capture());
        return rows.getValue();
    }

    @Test
    @SuppressWarnings("unchecked")
    void 일분_값으로_5분_값을_만들고_끝난_구간의_15분_수요전력과_그날_그달의_피크를_만든다() {
        LocalDateTime now = TODAY.atTime(13, 16, 10);
        lastMadeAt("dr_demand_5min", ts(13, 5));
        lastMadeAt("dr_demand_15min", ts(12, 45));
        stored("dr_demand_1min", values(13, 10, 1, 2.0, 2.0, 2.0, 2.0, 2.0));
        stored("dr_demand_5min", values(12, 30, 5, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 3.0, 3.0, 3.0));
        stored("dr_demand_15min", values(12, 30, 15, 1.0, 1.0, 3.0));
        when(jdbcTemplate.query(contains("FROM dr_peak"), any(RowMapper.class), any(), any(), any(), any()))
                .thenReturn(List.of(new Peak(3.0, at(13, 0), 1.0, at(12, 30), 1.25)));

        assertEquals(3, service.aggregate15min(now));

        // 5분: 마지막으로 만든 구간의 15분 앞(12:50)부터 진행 중인 구간의 끝(13:20)까지 다시 계산한다
        verify(jdbcTemplate).query(contains("value_kw FROM dr_demand_1min"), any(RowMapper.class), eq(1L), eq(ts(12, 50)), eq(ts(13, 20)));
        List<Object[]> five = upsertedRows("dr_demand_5min");
        assertEquals(1, five.size());
        assertEquals(1L, five.get(0)[0]);
        assertEquals(ts(13, 10), five.get(0)[1]);
        assertEquals(2.0, five.get(0)[2]);
        assertEquals(5, five.get(0)[3]);

        // 15분: 마지막으로 만든 구간의 하나 앞(12:30)부터 방금 끝난 구간(13:15 미만)까지
        verify(jdbcTemplate).query(contains("value_kw FROM dr_demand_5min"), any(RowMapper.class), eq(1L), eq(ts(12, 30)), eq(ts(13, 15)));
        List<Object[]> fifteen = upsertedRows("dr_demand_15min");
        assertEquals(3, fifteen.size());
        assertEquals(ts(13, 0), fifteen.get(2)[1]);
        assertEquals(3.0, fifteen.get(2)[2]);

        // 사용량 (1+1+3)×0.25 = 1.25kWh
        Date today = Date.valueOf(TODAY);
        verify(jdbcTemplate).update(contains("INSERT INTO dr_peak"), eq(1L), eq("DAY"), eq(today),
                eq(3.0), eq(ts(13, 0)), eq(1.0), eq(ts(12, 30)), eq(1.25), any());
        verify(jdbcTemplate).update(contains("INSERT INTO dr_peak"), eq(1L), eq("MONTH"), eq(today),
                eq(3.0), eq(ts(13, 0)), eq(1.0), eq(ts(12, 30)), eq(1.25), any());
    }

    @Test
    void 오분_값이_3개가_안_되는_구간은_15분_수요전력을_만들지_않는다() {
        lastMadeAt("dr_demand_5min", ts(13, 5));
        lastMadeAt("dr_demand_15min", ts(12, 45));
        stored("dr_demand_1min", List.of());
        stored("dr_demand_5min", values(12, 30, 5, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 3.0, 3.0));

        service.aggregate15min(TODAY.atTime(13, 15, 10));

        List<Object[]> fifteen = upsertedRows("dr_demand_15min");
        assertEquals(2, fifteen.size());
        assertEquals(ts(12, 30), fifteen.get(0)[1]);
        assertEquals(ts(12, 45), fifteen.get(1)[1]);
    }

    @Test
    void 받은_값이_하나도_없으면_아무것도_만들지_않는다() {
        assertEquals(0, service.aggregate15min(TODAY.atTime(13, 16, 10)));

        verify(jdbcTemplate, never()).batchUpdate(anyString(), anyList());
    }

    @Test
    @SuppressWarnings("unchecked")
    void 처음_집계할_때는_가장_오래된_값이_든_구간부터_시작한다() {
        when(jdbcTemplate.queryForObject(contains("min(start_at) FROM dr_demand_1min"), eq(Timestamp.class), eq(1L))).thenReturn(ts(12, 7));
        when(jdbcTemplate.queryForObject(contains("min(start_at) FROM dr_demand_5min"), eq(Timestamp.class), eq(1L))).thenReturn(ts(12, 20));

        service.aggregate15min(TODAY.atTime(13, 16, 10));

        verify(jdbcTemplate).query(contains("value_kw FROM dr_demand_1min"), any(RowMapper.class), eq(1L), eq(ts(12, 5)), eq(ts(13, 20)));
        verify(jdbcTemplate).query(contains("value_kw FROM dr_demand_5min"), any(RowMapper.class), eq(1L), eq(ts(12, 15)), eq(ts(13, 15)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 보충_수집으로_채워진_구간은_15분_단위로_넓혀_다시_계산하되_끝나지_않은_15분은_만들지_않는다() {
        // 지금은 13:20, 13:15~13:30 구간은 아직 끝나지 않았다
        stored("dr_demand_1min", values(13, 0, 1, 1.0, 1.0, 1.0, 1.0, 1.0));
        stored("dr_demand_5min", values(13, 0, 5, 1.0, 2.0, 3.0));

        assertEquals(1, service.reaggregate(1L, at(13, 10), at(13, 18), TODAY.atTime(13, 20)));

        verify(jdbcTemplate).query(contains("value_kw FROM dr_demand_1min"), any(RowMapper.class), eq(1L), eq(ts(13, 0)), eq(ts(13, 30)));
        verify(jdbcTemplate).query(contains("value_kw FROM dr_demand_5min"), any(RowMapper.class), eq(1L), eq(ts(13, 0)), eq(ts(13, 15)));
        List<Object[]> fifteen = upsertedRows("dr_demand_15min");
        assertEquals(1, fifteen.size());
        assertEquals(ts(13, 0), fifteen.get(0)[1]);
        assertEquals(2.0, fifteen.get(0)[2]);
    }

    @Test
    void 피크_보정은_마지막으로_만든_날부터_오늘까지_다시_계산한다() {
        // 마지막으로 만든 날의 줄은 꺼지기 전까지의 값만 담고 있으므로 그날부터 다시 계산한다
        when(jdbcTemplate.queryForObject(contains("max(period_start) FROM dr_peak"), eq(Date.class), eq("DAY")))
                .thenReturn(Date.valueOf(TODAY.minusDays(3)));

        assertEquals(4, service.aggregateDailyCatchUp(TODAY));
    }

    @Test
    void 피크_보정은_어제를_항상_다시_계산한다() {
        when(jdbcTemplate.queryForObject(contains("max(period_start) FROM dr_peak"), eq(Date.class), eq("DAY")))
                .thenReturn(Date.valueOf(TODAY));

        assertEquals(2, service.aggregateDailyCatchUp(TODAY));
    }

    @Test
    void 피크_보정은_한_번에_31일까지만_거슬러_올라간다() {
        when(jdbcTemplate.queryForObject(contains("max(period_start) FROM dr_peak"), eq(Date.class), eq("DAY")))
                .thenReturn(Date.valueOf(TODAY.minusDays(100)));

        assertEquals(32, service.aggregateDailyCatchUp(TODAY));
    }

    @Test
    void 피크도_15분_수요전력도_없으면_보정할_것이_없다() {
        assertEquals(0, service.aggregateDailyCatchUp(TODAY));
    }
}
