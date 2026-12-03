package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/** 건물의 전력 값 조회. 건물 설정의 기준 계측기(dr_place_config.meter_id) 값을 쓴다 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DemandService {
    private final JdbcTemplate jdbcTemplate;
    private final SiteDrConfigRepository siteDrConfigRepository;

    public Optional<Long> findMeterId(UUID siteUuid) {
        if (siteUuid == null) return Optional.empty();
        return siteDrConfigRepository.findById(siteUuid).map(SiteDrConfig::getMeterId);
    }

    /** 구간 시작이 [from, to) 에 드는 5분 값(dr_demand_5min)의 평균 kW. 값이 하나도 없으면 null */
    public Double average5minKw(UUID siteUuid, LocalDateTime from, LocalDateTime to) {
        Long meterId = findMeterId(siteUuid).orElse(null);
        if (meterId == null) return null;
        return jdbcTemplate.queryForObject(
                "SELECT avg(value_kw) FROM dr_demand_5min WHERE meter_id = ? AND start_at >= ? AND start_at < ?",
                Double.class, meterId, Timestamp.valueOf(from), Timestamp.valueOf(to));
    }

    /** 구간 시작이 [from, to) 에 드는 1분 값(dr_demand_1min) 중 가장 최근 것 (kW). 없으면 null */
    public Double latest1minKw(UUID siteUuid, LocalDateTime from, LocalDateTime to) {
        Long meterId = findMeterId(siteUuid).orElse(null);
        if (meterId == null) return null;
        return jdbcTemplate.query(
                "SELECT value_kw FROM dr_demand_1min WHERE meter_id = ? AND start_at >= ? AND start_at < ? " +
                        "ORDER BY start_at DESC LIMIT 1",
                (rs, i) -> rs.getDouble("value_kw"), meterId, Timestamp.valueOf(from), Timestamp.valueOf(to))
                .stream().findFirst().orElse(null);
    }

    /** 구간 시작이 [from, to) 에 드는 5분 값에 들어간 1분 값의 개수 (다 들어왔으면 구간의 분 수와 같다) */
    public int count1minSamples(UUID siteUuid, LocalDateTime from, LocalDateTime to) {
        Long meterId = findMeterId(siteUuid).orElse(null);
        if (meterId == null) return 0;
        Integer count = jdbcTemplate.queryForObject(
                "SELECT coalesce(sum(sample_count), 0) FROM dr_demand_5min WHERE meter_id = ? AND start_at >= ? AND start_at < ?",
                Integer.class, meterId, Timestamp.valueOf(from), Timestamp.valueOf(to));
        return count == null ? 0 : count;
    }

    public int count5min(UUID siteUuid, LocalDateTime from, LocalDateTime to) {
        Long meterId = findMeterId(siteUuid).orElse(null);
        if (meterId == null) return 0;
        Integer count = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM dr_demand_5min WHERE meter_id = ? AND start_at >= ? AND start_at < ?",
                Integer.class, meterId, Timestamp.valueOf(from), Timestamp.valueOf(to));
        return count == null ? 0 : count;
    }
}
