package com.companywe.communitydr.api.repository.query;

import com.companywe.communitydr.api.dto.AdminHouseholdDto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/** 운영자 참여자(거주자) 관리 조회: 거주자 명단 전체 + 가입한 세대의 크레딧·참여 횟수 */
@Repository
@RequiredArgsConstructor
public class AdminHouseholdQueryRepository {
    /** 가입 여부 조건 */
    public static final String ALL = "ALL", JOINED = "JOINED", NOT_JOINED = "NOT_JOINED";

    private static final String WHERE =
            "  FROM hshld h " +
            " WHERE h.site_uuid = :site AND h.del_flag = false " +
            "   AND (:keyword = '' OR h.hshld_nm ILIKE :like OR (h.dong || '동' || h.ho || '호') ILIKE :like) " +
            "   AND (:joined = 'ALL' OR (:joined = 'JOINED' AND h.user_uuid IS NOT NULL) " +
            "                        OR (:joined = 'NOT_JOINED' AND h.user_uuid IS NULL)) ";

    private static final RowMapper<AdminHouseholdDto.ItemDto> MAPPER = (rs, i) -> {
        boolean joined = rs.getBoolean("joined");
        return AdminHouseholdDto.ItemDto.builder()
                .householdId(rs.getLong("hshld_id"))
                .householdName(rs.getString("hshld_nm"))
                .dong(rs.getString("dong"))
                .ho(rs.getString("ho"))
                .joined(joined)
                .expectedCredit(joined ? rs.getInt("expected_crdt") : null)
                .totalCredit(joined ? rs.getInt("total_crdt") : null)
                .participationCount(joined ? rs.getInt("prtcp_cnt") : null)
                .build();
    };

    private final NamedParameterJdbcTemplate jdbc;

    /** 동·호수 순. limit 이 null 이면 전부(엑셀 내려받기) */
    public List<AdminHouseholdDto.ItemDto> findAll(UUID siteUuid, String keyword, String joined, Integer offset, Integer limit) {
        MapSqlParameterSource params = params(siteUuid, keyword, joined);
        String sql =
                "SELECT h.hshld_id, h.hshld_nm, h.dong, h.ho, (h.user_uuid IS NOT NULL) AS joined, " +
                "       (SELECT coalesce(sum(c.crdt_amt), 0) FROM crdt_hst c " +
                "         WHERE c.user_uuid = h.user_uuid AND c.crdt_stat_cd = 'SETTLING') AS expected_crdt, " +
                "       (SELECT coalesce(sum(c.crdt_amt), 0) FROM crdt_hst c " +
                "         WHERE c.user_uuid = h.user_uuid AND c.crdt_stat_cd IN ('WAITING', 'PAID')) AS total_crdt, " +
                "       (SELECT count(*) FROM dr_evt_prtcp p JOIN dr_evt e ON e.evt_id = p.evt_id " +
                "         WHERE p.user_uuid = h.user_uuid AND e.evt_stat_cd = 'ENDED') AS prtcp_cnt " +
                WHERE +
                " ORDER BY lpad(h.dong, 10, '0'), lpad(h.ho, 10, '0'), h.hshld_id";
        if (limit != null) {
            sql += " LIMIT :limit OFFSET :offset";
            params.addValue("limit", limit).addValue("offset", offset);
        }
        return jdbc.query(sql, params, MAPPER);
    }

    public int count(UUID siteUuid, String keyword, String joined) {
        Integer count = jdbc.queryForObject("SELECT count(*) " + WHERE, params(siteUuid, keyword, joined), Integer.class);
        return count == null ? 0 : count;
    }

    /** 검색어는 이름 또는 동·호수("101동 101호", "101동", "101호")의 일부. 띄어쓰기는 무시한다 */
    private static MapSqlParameterSource params(UUID siteUuid, String keyword, String joined) {
        String word = keyword == null ? "" : keyword.replaceAll("\\s+", "");
        String escaped = word.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return new MapSqlParameterSource("site", siteUuid.toString())
                .addValue("keyword", word)
                .addValue("like", "%" + escaped + "%")
                .addValue("joined", JOINED.equals(joined) || NOT_JOINED.equals(joined) ? joined : ALL);
    }
}
