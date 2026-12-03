package com.companywe.communitydr.api.repository.query;

import com.companywe.communitydr.api.dto.AdminAlarmDto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class AdminAlarmQueryRepository {
    private static final String FROM =
            "  FROM dr_alarm a " +
            "  LEFT JOIN dr_event e ON e.id = a.event_id " +
            " WHERE (e.place_id = :site OR a.event_id IS NULL) " +
            "   AND a.sent_at >= :from AND a.sent_at < :to " +
            "   AND (:alarmType = '' OR a.type = :alarmType) " +
            "   AND (:channel = '' OR a.channel = :channel) ";

    private final NamedParameterJdbcTemplate jdbc;

    /** from, to 는 발송일 범위 (둘 다 포함). null 이면 제한하지 않는다 */
    public List<AdminAlarmDto.ItemDto> findAll(UUID siteUuid, LocalDate from, LocalDate to, String alarmTypeCode,
                                               String channelCode, int offset, int limit) {
        return jdbc.query(
                "SELECT a.id, a.sent_at, a.event_id, e.start_at, e.end_at, a.type, a.channel, " +
                "       a.target_count, a.success_count, a.fail_count, a.remark " +
                FROM +
                " ORDER BY a.sent_at DESC, a.id DESC LIMIT :limit OFFSET :offset",
                params(siteUuid, from, to, alarmTypeCode, channelCode).addValue("limit", limit).addValue("offset", offset),
                (rs, i) -> AdminAlarmDto.ItemDto.builder()
                        .alarmId(rs.getLong("id"))
                        .sendDateTime(rs.getTimestamp("sent_at").toLocalDateTime())
                        .eventId((Long) rs.getObject("event_id"))
                        .eventStartDateTime(rs.getTimestamp("start_at") == null ? null : rs.getTimestamp("start_at").toLocalDateTime())
                        .eventEndDateTime(rs.getTimestamp("end_at") == null ? null : rs.getTimestamp("end_at").toLocalDateTime())
                        .alarmTypeCode(rs.getString("type"))
                        .channelCode(rs.getString("channel"))
                        .targetCount((Integer) rs.getObject("target_count"))
                        .successCount((Integer) rs.getObject("success_count"))
                        .failCount((Integer) rs.getObject("fail_count"))
                        .remark(rs.getString("remark"))
                        .build());
    }

    public int count(UUID siteUuid, LocalDate from, LocalDate to, String alarmTypeCode, String channelCode) {
        Integer count = jdbc.queryForObject("SELECT count(*) " + FROM,
                params(siteUuid, from, to, alarmTypeCode, channelCode), Integer.class);
        return count == null ? 0 : count;
    }

    private static MapSqlParameterSource params(UUID siteUuid, LocalDate from, LocalDate to, String alarmTypeCode, String channelCode) {
        LocalDate start = from == null ? LocalDate.of(2000, 1, 1) : from;
        LocalDate end = to == null ? LocalDate.of(2999, 12, 31) : to;
        return new MapSqlParameterSource("site", siteUuid)
                .addValue("from", Timestamp.valueOf(start.atStartOfDay()))
                .addValue("to", Timestamp.valueOf(end.plusDays(1).atStartOfDay()))
                .addValue("alarmType", alarmTypeCode == null ? "" : alarmTypeCode.trim())
                .addValue("channel", channelCode == null ? "" : channelCode.trim());
    }
}
