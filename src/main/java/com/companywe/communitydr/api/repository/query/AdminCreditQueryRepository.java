package com.companywe.communitydr.api.repository.query;

import com.companywe.communitydr.api.domain.Section;
import com.companywe.communitydr.api.dto.AdminCreditDto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 크레딧은 세대 단위로 쌓이고, 건물은 그 세대의 동(section_group)이 속한 건물로 가린다 */
@Repository
@RequiredArgsConstructor
public class AdminCreditQueryRepository {
    private static final String FROM =
            "  FROM dr_credit c " +
            "  JOIN section s ON s.id = c.section_id " +
            "  JOIN section_group g ON g.id = s.group_id " +
            "  LEFT JOIN dr_user u ON u.id = c.user_id " +
            " WHERE g.place_id = :site ";
    private static final String SELECT =
            "SELECT c.id, c.credit_date, c.type, c.amount, c.status, c.event_id, u.name AS user_name, " +
            "       g.name AS dong_name, s.name AS ho_name ";

    private static final RowMapper<AdminCreditDto.ItemDto> MAPPER = (rs, i) -> AdminCreditDto.ItemDto.builder()
            .creditId(rs.getLong("id"))
            .creditDate(rs.getDate("credit_date").toLocalDate())
            .creditTypeCode(rs.getString("type"))
            .creditAmount(rs.getInt("amount"))
            .creditStatusCode(rs.getString("status"))
            .eventId((Long) rs.getObject("event_id"))
            .userName(rs.getString("user_name"))
            .dong(strip(rs.getString("dong_name"), Section.DONG_SUFFIX))
            .ho(strip(rs.getString("ho_name"), Section.HO_SUFFIX))
            .build();

    private final NamedParameterJdbcTemplate jdbc;

    public Map<String, Long> sumByStatus(UUID siteUuid) {
        Map<String, Long> sums = new HashMap<>();
        jdbc.query("SELECT c.status, coalesce(sum(c.amount), 0) AS amt " + FROM + " GROUP BY c.status",
                params(siteUuid), rs -> { sums.put(rs.getString("status"), rs.getLong("amt")); });
        return sums;
    }

    /** limit 이 null 이면 전부 */
    public List<AdminCreditDto.ItemDto> findAll(UUID siteUuid, Collection<String> statuses, Integer offset, Integer limit) {
        MapSqlParameterSource params = params(siteUuid).addValue("statuses", statuses);
        String sql = SELECT + FROM + " AND c.status IN (:statuses) " +
                " ORDER BY c.credit_date DESC, c.id DESC";
        if (limit != null) {
            sql += " LIMIT :limit OFFSET :offset";
            params.addValue("limit", limit).addValue("offset", offset);
        }
        return jdbc.query(sql, params, MAPPER);
    }

    public int count(UUID siteUuid, Collection<String> statuses) {
        Integer count = jdbc.queryForObject("SELECT count(*) " + FROM + " AND c.status IN (:statuses)",
                params(siteUuid).addValue("statuses", statuses), Integer.class);
        return count == null ? 0 : count;
    }

    public AdminCreditDto.ItemDto findOne(UUID siteUuid, Long creditId) {
        List<AdminCreditDto.ItemDto> rows = jdbc.query(SELECT + FROM + " AND c.id = :creditId",
                params(siteUuid).addValue("creditId", creditId), MAPPER);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 지급 대기일 때만 지급 완료로 바꾼다. 바뀐 줄 수를 돌려준다(두 번 처리 방지) */
    public int pay(Long creditId, String payUserId, LocalDateTime now) {
        return jdbc.update(
                "UPDATE dr_credit SET status = 'PAID', paid_at = :now, paid_by = :payUserId, updated_at = :now " +
                " WHERE id = :creditId AND status = 'WAITING'",
                new MapSqlParameterSource("creditId", creditId).addValue("payUserId", payUserId)
                        .addValue("now", Timestamp.valueOf(now)));
    }

    /** 건물의 정산 중인 내역을 모두 지급 대기로 바꾸고, 바뀐 내역의 금액을 돌려준다 */
    public List<Integer> confirmSettling(UUID siteUuid, LocalDateTime now) {
        return jdbc.query(
                "UPDATE dr_credit SET status = 'WAITING', confirmed_at = :now, updated_at = :now " +
                " WHERE status = 'SETTLING' AND id IN (SELECT c.id " + FROM + ") " +
                " RETURNING amount",
                params(siteUuid).addValue("now", Timestamp.valueOf(now)),
                (rs, i) -> rs.getInt("amount"));
    }

    private static MapSqlParameterSource params(UUID siteUuid) {
        return new MapSqlParameterSource("site", siteUuid);
    }

    private static String strip(String value, String suffix) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.endsWith(suffix) ? trimmed.substring(0, trimmed.length() - suffix.length()) : trimmed;
    }
}
