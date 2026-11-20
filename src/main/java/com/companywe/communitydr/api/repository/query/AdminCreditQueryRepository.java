package com.companywe.communitydr.api.repository.query;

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

/**
 * 운영자 크레딧 관리 조회.
 * 세대는 지금 연결된 세대를 쓰고, 탈퇴해서 연결이 끊긴 계정은 그 이벤트에 참여했을 때의 세대를 쓴다.
 * 건물은 세대 → 이벤트 순으로 가린다. 둘 다 없는 내역(탈퇴한 계정의 회원가입 크레딧)은 건물이 한 곳이라 그대로 포함한다.
 */
@Repository
@RequiredArgsConstructor
public class AdminCreditQueryRepository {
    private static final String FROM =
            "  FROM crdt_hst c " +
            "  JOIN users u ON u.user_uuid = c.user_uuid " +
            "  LEFT JOIN hshld h ON h.user_uuid = c.user_uuid AND h.del_flag = false " +
            "  LEFT JOIN dr_evt e ON e.evt_id = c.evt_id " +
            "  LEFT JOIN dr_evt_prtcp p ON p.evt_id = c.evt_id AND p.user_uuid = c.user_uuid " +
            "  LEFT JOIN hshld ph ON ph.hshld_id = p.hshld_id " +
            " WHERE coalesce(h.site_uuid, e.site_uuid, :site) = :site ";
    private static final String SELECT =
            "SELECT c.crdt_id, c.crdt_dt, c.crdt_typ_cd, c.crdt_amt, c.crdt_stat_cd, c.evt_id, " +
            "       coalesce(h.hshld_nm, ph.hshld_nm, u.user_nm) AS hshld_nm, " +
            "       coalesce(h.dong, ph.dong) AS dong, coalesce(h.ho, ph.ho) AS ho ";

    private static final RowMapper<AdminCreditDto.ItemDto> MAPPER = (rs, i) -> AdminCreditDto.ItemDto.builder()
            .creditId(rs.getLong("crdt_id"))
            .creditDate(rs.getDate("crdt_dt").toLocalDate())
            .creditTypeCode(rs.getString("crdt_typ_cd"))
            .creditAmount(rs.getInt("crdt_amt"))
            .creditStatusCode(rs.getString("crdt_stat_cd"))
            .eventId((Long) rs.getObject("evt_id"))
            .householdName(rs.getString("hshld_nm"))
            .dong(rs.getString("dong"))
            .ho(rs.getString("ho"))
            .build();

    private final NamedParameterJdbcTemplate jdbc;

    /** 상태별 금액 합계 */
    public Map<String, Long> sumByStatus(UUID siteUuid) {
        Map<String, Long> sums = new HashMap<>();
        jdbc.query("SELECT c.crdt_stat_cd, coalesce(sum(c.crdt_amt), 0) AS amt " + FROM + " GROUP BY c.crdt_stat_cd",
                params(siteUuid), rs -> { sums.put(rs.getString("crdt_stat_cd"), rs.getLong("amt")); });
        return sums;
    }

    /** 상태에 해당하는 내역 (최근 날짜부터). limit 이 null 이면 전부 */
    public List<AdminCreditDto.ItemDto> findAll(UUID siteUuid, Collection<String> statuses, Integer offset, Integer limit) {
        MapSqlParameterSource params = params(siteUuid).addValue("statuses", statuses);
        String sql = SELECT + FROM + " AND c.crdt_stat_cd IN (:statuses) " +
                " ORDER BY c.crdt_dt DESC, c.crdt_id DESC";
        if (limit != null) {
            sql += " LIMIT :limit OFFSET :offset";
            params.addValue("limit", limit).addValue("offset", offset);
        }
        return jdbc.query(sql, params, MAPPER);
    }

    public int count(UUID siteUuid, Collection<String> statuses) {
        Integer count = jdbc.queryForObject("SELECT count(*) " + FROM + " AND c.crdt_stat_cd IN (:statuses)",
                params(siteUuid).addValue("statuses", statuses), Integer.class);
        return count == null ? 0 : count;
    }

    public AdminCreditDto.ItemDto findOne(UUID siteUuid, Long creditId) {
        List<AdminCreditDto.ItemDto> rows = jdbc.query(SELECT + FROM + " AND c.crdt_id = :creditId",
                params(siteUuid).addValue("creditId", creditId), MAPPER);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 지급 처리: 지급 대기일 때만 지급 완료로 바꾼다. 바뀐 줄 수를 돌려준다(두 번 처리 방지) */
    public int pay(Long creditId, String payUserId, LocalDateTime now) {
        return jdbc.update(
                "UPDATE crdt_hst SET crdt_stat_cd = 'PAID', pay_dtm = :now, pay_user_id = :payUserId, upt_dtm = :now " +
                " WHERE crdt_id = :creditId AND crdt_stat_cd = 'WAITING'",
                new MapSqlParameterSource("creditId", creditId).addValue("payUserId", payUserId)
                        .addValue("now", Timestamp.valueOf(now)));
    }

    /** 정산 확정: 건물의 정산 중인 내역을 모두 지급 대기로 바꾼다. 바뀐 내역의 금액을 돌려준다 */
    public List<Integer> confirmSettling(UUID siteUuid, LocalDateTime now) {
        return jdbc.query(
                "UPDATE crdt_hst SET crdt_stat_cd = 'WAITING', cfm_dtm = :now, upt_dtm = :now " +
                " WHERE crdt_stat_cd = 'SETTLING' AND crdt_id IN (SELECT c.crdt_id " + FROM + ") " +
                " RETURNING crdt_amt",
                params(siteUuid).addValue("now", Timestamp.valueOf(now)),
                (rs, i) -> rs.getInt("crdt_amt"));
    }

    private static MapSqlParameterSource params(UUID siteUuid) {
        return new MapSqlParameterSource("site", siteUuid.toString());
    }
}
