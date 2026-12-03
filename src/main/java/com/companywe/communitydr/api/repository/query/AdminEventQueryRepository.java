package com.companywe.communitydr.api.repository.query;

import com.companywe.communitydr.api.domain.Section;
import com.companywe.communitydr.api.dto.AdminEventDto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class AdminEventQueryRepository {
    private final NamedParameterJdbcTemplate jdbc;

    /** 총 참여 횟수는 그 세대가 이 건물의 종료된 이벤트에 참여한 횟수 (참여는 세대 단위) */
    public List<AdminEventDto.ParticipantDto> findParticipants(UUID siteUuid, Long eventId, long endedEventCount, int offset, int limit) {
        return jdbc.query(
                "SELECT u.name AS user_name, g.name AS dong_name, s.name AS ho_name, p.joined_at, " +
                "       (SELECT count(*) FROM dr_event_participant_guide pg WHERE pg.participant_id = p.id) AS checked_count, " +
                "       (SELECT count(*) FROM dr_event_participant p2 JOIN dr_event e2 ON e2.id = p2.event_id " +
                "         WHERE p2.section_id = p.section_id AND e2.place_id = :site AND e2.status = 'ENDED') AS total_count " +
                "  FROM dr_event_participant p " +
                "  JOIN dr_user u ON u.id = p.user_id " +
                "  JOIN section s ON s.id = p.section_id " +
                "  JOIN section_group g ON g.id = s.group_id " +
                " WHERE p.event_id = :eventId " +
                " ORDER BY p.joined_at, p.id " +
                " LIMIT :limit OFFSET :offset",
                new MapSqlParameterSource("site", siteUuid).addValue("eventId", eventId)
                        .addValue("limit", limit).addValue("offset", offset),
                (rs, i) -> {
                    int totalCount = rs.getInt("total_count");
                    return AdminEventDto.ParticipantDto.builder()
                            .userName(rs.getString("user_name"))
                            .dong(strip(rs.getString("dong_name"), Section.DONG_SUFFIX))
                            .ho(strip(rs.getString("ho_name"), Section.HO_SUFFIX))
                            .participatedAt(rs.getTimestamp("joined_at").toLocalDateTime())
                            .checkedCount(rs.getInt("checked_count"))
                            .totalParticipationCount(totalCount)
                            .participationRate(participationRate(totalCount, endedEventCount))
                            .build();
                });
    }

    /** 참여율(%). 종료된 이벤트가 없으면 0 */
    public static int participationRate(int totalParticipationCount, long endedEventCount) {
        if (endedEventCount <= 0) return 0;
        return (int) Math.min(100, Math.round(totalParticipationCount * 100.0 / endedEventCount));
    }

    /** 차수는 dr_event.id 이고 DB 가 순서대로 매긴다. 번호표가 한 번도 쓰이지 않았으면 last_value 가 곧 다음 번호다 */
    public long nextEventNo() {
        Long next = jdbc.getJdbcTemplate().queryForObject(
                "SELECT greatest(coalesce((SELECT max(id) FROM dr_event), 0) + 1, " +
                "                CASE WHEN is_called THEN last_value + 1 ELSE last_value END) " +
                "  FROM dr_event_id_seq", Long.class);
        return next == null ? 1 : next;
    }

    private static String strip(String value, String suffix) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.endsWith(suffix) ? trimmed.substring(0, trimmed.length() - suffix.length()) : trimmed;
    }
}
