package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.dto.PowerStatusDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.stereotype.Service;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** 메인 화면의 날씨와 태양광 발전량. 기존 서비스(BEMS TP 플랫폼)가 쌓는 테이블을 읽기만 한다 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SiteEnvironmentService {
    /** 이보다 오래된 날씨 값은 값 없음으로 본다 (시간) */
    static final int WEATHER_MAX_AGE_HOURS = 3;
    /** 기존 서비스가 태양광 계측기에 붙인 종류 값 (thing.type) */
    static final String PV_THING_TYPE = "pv";

    private final JdbcTemplate jdbcTemplate;

    /** 건물의 행정구역(place.adm_cd)의 가장 최근 날씨. 행정구역이나 최근 값이 없으면 null */
    public PowerStatusDto.WeatherDto findWeather(UUID siteUuid, LocalDateTime now) {
        return queryOrNull("날씨",
                "SELECT w.\"timestamp\", w.tmp, w.reh, w.sky, w.pty " +
                        "  FROM place p JOIN admin_div_weather w ON w.adm_cd = p.adm_cd " +
                        " WHERE p.id = ? AND w.\"timestamp\" <= ? AND w.\"timestamp\" >= ? " +
                        " ORDER BY w.\"timestamp\" DESC LIMIT 1",
                ps -> {
                    ps.setObject(1, siteUuid);
                    ps.setTimestamp(2, Timestamp.valueOf(now));
                    ps.setTimestamp(3, Timestamp.valueOf(now.minusHours(WEATHER_MAX_AGE_HOURS)));
                },
                rs -> {
                    if (!rs.next()) return null;
                    return PowerStatusDto.WeatherDto.builder()
                            .measuredAt(rs.getTimestamp(1).toLocalDateTime())
                            .temperature(round1(getDouble(rs, 2)))
                            .humidity(round1(getDouble(rs, 3)))
                            .skyCode(getInteger(rs, 4))
                            .precipitationCode(getInteger(rs, 5))
                            .build();
                });
    }

    /** 태양광 계측기가 rawdata 에 남긴 1시간 발전량(contents 의 energy, kWh)의 오늘 합계. 계측기나 오늘 값이 없으면 null */
    public Double findTodayPvKwh(UUID siteUuid, LocalDate today) {
        return queryOrNull("태양광 발전량",
                // energy 가 숫자로 읽히는 줄만 더한다 (숫자가 아닌 값 때문에 질의가 실패하지 않게)
                // 정규식에 물음표를 쓰지 않는다 (JDBC 가 값 자리 표시로 읽을 수 있다)
                "SELECT sum(CASE WHEN r.contents->>'energy' ~ '^[-]{0,1}[0-9]+([.][0-9]+){0,1}$' " +
                        "                THEN (r.contents->>'energy')::double precision END) " +
                        "  FROM rawdata r " +
                        " WHERE r.thing_id IN (SELECT t.id FROM thing t " +
                        "                        JOIN section s ON s.id = t.section_id " +
                        "                        JOIN section_group g ON g.id = s.group_id " +
                        "                       WHERE g.place_id = ? AND t.type = ?) " +
                        "   AND r.\"timestamp\" >= ? AND r.\"timestamp\" < ?",
                ps -> {
                    ps.setObject(1, siteUuid);
                    ps.setString(2, PV_THING_TYPE);
                    ps.setTimestamp(3, Timestamp.valueOf(today.atStartOfDay()));
                    ps.setTimestamp(4, Timestamp.valueOf(today.plusDays(1).atStartOfDay()));
                },
                rs -> rs.next() ? round1(getDouble(rs, 1)) : null);
    }

    /**
     * 저장점을 걸고 조회해, 실패하면 저장점까지만 되돌리고 null 을 돌려준다. 트랜잭션 밖(자동 커밋)이면 저장점 없이 조회한다.
     * (PostgreSQL 은 질의 하나가 실패하면 그 트랜잭션의 다음 질의도 모두 실패하는데, 조회가 실패해도 메인 화면은 나와야 한다)
     */
    private <T> T queryOrNull(String name, String sql, PreparedStatementSetter setter, ResultSetExtractor<T> extractor) {
        return jdbcTemplate.execute((ConnectionCallback<T>) con -> {
            Savepoint savepoint = con.getAutoCommit() ? null : con.setSavepoint();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                setter.setValues(ps);
                T result;
                try (ResultSet rs = ps.executeQuery()) {
                    result = extractor.extractData(rs);
                }
                if (savepoint != null) con.releaseSavepoint(savepoint);
                return result;
            } catch (SQLException e) {
                if (savepoint != null) con.rollback(savepoint);
                log.warn("[main] {} 조회 실패: {}", name, e.getMessage());
                return null;
            }
        });
    }

    private static Double getDouble(ResultSet rs, int column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }

    private static Integer getInteger(ResultSet rs, int column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    private static Double round1(Double value) {
        return value == null ? null : Math.round(value * 10) / 10.0;
    }
}
