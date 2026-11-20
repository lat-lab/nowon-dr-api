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

/** 운영자 알람 관리 조회: 발송 이력 (최근 발송부터) */
@Repository
@RequiredArgsConstructor
public class AdminAlarmQueryRepository {
    private static final String FROM =
            "  FROM alarm_hst a " +
            "  LEFT JOIN dr_evt e ON e.evt_id = a.evt_id " +
            " WHERE coalesce(e.site_uuid, :site) = :site " +
            "   AND a.send_dtm >= :from AND a.send_dtm < :to " +
            "   AND (:alarmType = '' OR a.alarm_typ_cd = :alarmType) " +
            "   AND (:channel = '' OR a.chnl_cd = :channel) ";

    private final NamedParameterJdbcTemplate jdbc;

    /** @param from, to 발송일 범위 (둘 다 포함). null 이면 제한하지 않는다 */
    public List<AdminAlarmDto.ItemDto> findAll(UUID siteUuid, LocalDate from, LocalDate to, String alarmTypeCode,
                                               String channelCode, int offset, int limit) {
        return jdbc.query(
                "SELECT a.alarm_id, a.send_dtm, a.evt_id, e.evt_st_dtm, e.evt_ed_dtm, a.alarm_typ_cd, a.chnl_cd, " +
                "       a.trgt_cnt, a.succ_cnt, a.fail_cnt, a.rmk " +
                FROM +
                " ORDER BY a.send_dtm DESC, a.alarm_id DESC LIMIT :limit OFFSET :offset",
                params(siteUuid, from, to, alarmTypeCode, channelCode).addValue("limit", limit).addValue("offset", offset),
                (rs, i) -> AdminAlarmDto.ItemDto.builder()
                        .alarmId(rs.getLong("alarm_id"))
                        .sendDateTime(rs.getTimestamp("send_dtm").toLocalDateTime())
                        .eventId((Long) rs.getObject("evt_id"))
                        .eventStartDateTime(rs.getTimestamp("evt_st_dtm") == null ? null : rs.getTimestamp("evt_st_dtm").toLocalDateTime())
                        .eventEndDateTime(rs.getTimestamp("evt_ed_dtm") == null ? null : rs.getTimestamp("evt_ed_dtm").toLocalDateTime())
                        .alarmTypeCode(rs.getString("alarm_typ_cd"))
                        .channelCode(rs.getString("chnl_cd"))
                        .targetCount((Integer) rs.getObject("trgt_cnt"))
                        .successCount((Integer) rs.getObject("succ_cnt"))
                        .failCount((Integer) rs.getObject("fail_cnt"))
                        .remark(rs.getString("rmk"))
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
        return new MapSqlParameterSource("site", siteUuid.toString())
                .addValue("from", Timestamp.valueOf(start.atStartOfDay()))
                .addValue("to", Timestamp.valueOf(end.plusDays(1).atStartOfDay()))
                .addValue("alarmType", alarmTypeCode == null ? "" : alarmTypeCode.trim())
                .addValue("channel", channelCode == null ? "" : channelCode.trim());
    }
}
