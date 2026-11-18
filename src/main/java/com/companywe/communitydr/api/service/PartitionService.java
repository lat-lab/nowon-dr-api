package com.companywe.communitydr.api.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 월 파티션 생성.
 * 대상 테이블(raw_hst, smd_data_1, smd_data_15, smd_cbl, flex_rsrc_stat)과 규칙은
 * DB 함수 fn_create_month_partitions 에 있다. 이미 있는 파티션은 건너뛰므로 여러 번 불러도 안전하다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartitionService {
    private static final DateTimeFormatter YYYYMM = DateTimeFormatter.ofPattern("yyyyMM");

    private final JdbcTemplate jdbcTemplate;
    private final Set<String> ensuredMonths = ConcurrentHashMap.newKeySet();

    /** 그 달의 파티션이 있도록 보장한다. 이미 확인한 달은 DB 를 다시 부르지 않는다 */
    public void ensureMonthPartitions(LocalDate month) {
        String key = month.format(YYYYMM);
        if (ensuredMonths.add(key)) {
            try {
                createMonthPartitions(month);
            } catch (RuntimeException e) {
                ensuredMonths.remove(key);
                throw e;
            }
        }
    }

    /**
     * @param month 만들 달에 속한 아무 날짜
     * @return 새로 만든 파티션 수
     */
    public int createMonthPartitions(LocalDate month) {
        LocalDate firstDay = month.withDayOfMonth(1);
        Integer created = jdbcTemplate.queryForObject(
                "SELECT fn_create_month_partitions(?)", Integer.class, Date.valueOf(firstDay));
        int count = created == null ? 0 : created;
        log.info("[partition] {} 파티션 확인 완료 (새로 만든 수: {})", firstDay.format(YYYYMM), count);
        return count;
    }
}
