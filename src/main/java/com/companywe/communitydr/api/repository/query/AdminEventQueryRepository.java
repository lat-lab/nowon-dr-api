package com.companywe.communitydr.api.repository.query;

import com.companywe.communitydr.api.dto.AdminEventDto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/** 운영자 이벤트 관리 조회 */
@Repository
@RequiredArgsConstructor
public class AdminEventQueryRepository {
    private final NamedParameterJdbcTemplate jdbc;

    /**
     * 이벤트별 참여자 (참여한 순서).
     * 총 참여 횟수는 그 계정이 이 건물의 종료된 이벤트에 참여한 횟수.
     */
    public List<AdminEventDto.ParticipantDto> findParticipants(UUID siteUuid, Long eventId, long endedEventCount, int offset, int limit) {
        return jdbc.query(
                "SELECT coalesce(h.hshld_nm, u.user_nm) AS hshld_nm, h.dong, h.ho, p.prtcp_dtm, " +
                "       (SELECT count(*) FROM dr_evt_prtcp_guide g WHERE g.prtcp_id = p.prtcp_id) AS chk_cnt, " +
                "       (SELECT count(*) FROM dr_evt_prtcp p2 JOIN dr_evt e2 ON e2.evt_id = p2.evt_id " +
                "         WHERE p2.user_uuid = p.user_uuid AND e2.site_uuid = :site AND e2.evt_stat_cd = 'ENDED') AS total_cnt " +
                "  FROM dr_evt_prtcp p " +
                "  JOIN users u ON u.user_uuid = p.user_uuid " +
                "  LEFT JOIN hshld h ON h.hshld_id = p.hshld_id " +
                " WHERE p.evt_id = :eventId " +
                " ORDER BY p.prtcp_dtm, p.prtcp_id " +
                " LIMIT :limit OFFSET :offset",
                new MapSqlParameterSource("site", siteUuid.toString()).addValue("eventId", eventId)
                        .addValue("limit", limit).addValue("offset", offset),
                (rs, i) -> {
                    int totalCount = rs.getInt("total_cnt");
                    return AdminEventDto.ParticipantDto.builder()
                            .householdName(rs.getString("hshld_nm"))
                            .dong(rs.getString("dong"))
                            .ho(rs.getString("ho"))
                            .participatedAt(rs.getTimestamp("prtcp_dtm").toLocalDateTime())
                            .checkedCount(rs.getInt("chk_cnt"))
                            .totalParticipationCount(totalCount)
                            .participationRate(participationRate(totalCount, endedEventCount))
                            .build();
                });
    }

    /** 참여율(%) = 총 참여 횟수 ÷ 종료된 이벤트 수. 종료된 이벤트가 없으면 0 */
    public static int participationRate(int totalParticipationCount, long endedEventCount) {
        if (endedEventCount <= 0) return 0;
        return (int) Math.min(100, Math.round(totalParticipationCount * 100.0 / endedEventCount));
    }

    /**
     * 다음에 붙을 이벤트 차수. 차수는 evt_id 이고 DB 가 순서대로 매긴다.
     * (번호표가 한 번도 쓰이지 않았으면 last_value 가 곧 다음 번호다)
     */
    public long nextEventNo() {
        Long next = jdbc.getJdbcTemplate().queryForObject(
                "SELECT greatest(coalesce((SELECT max(evt_id) FROM dr_evt), 0) + 1, " +
                "                CASE WHEN is_called THEN last_value + 1 ELSE last_value END) " +
                "  FROM dr_evt_evt_id_seq", Long.class);
        return next == null ? 1 : next;
    }
}
