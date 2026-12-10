package com.companywe.communitydr.api.repository.query;

import com.companywe.communitydr.api.dto.AdminHouseholdDto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** 크레딧과 참여 횟수는 세대 단위라서 같은 세대의 계정은 같은 값을 보여 준다 */
@Repository
@RequiredArgsConstructor
public class AdminHouseholdQueryRepository {
    public static final String ALL = "ALL", PENDING = "PENDING", APPROVED = "APPROVED", REJECTED = "REJECTED";

    /** "101동" → "101", "304호" → "304" (Section.getDong / getHo 와 같다) */
    static final String DONG = "regexp_replace(btrim(g.name), '동$', '')";
    static final String HO = "regexp_replace(btrim(s.name), '호$', '')";

    private static final String WHERE =
            "  FROM dr_user u " +
            "  LEFT JOIN section s ON s.id = u.section_id " +
            "  LEFT JOIN section_group g ON g.id = s.group_id " +
            " WHERE u.place_id = :site AND u.role = 'MEMBER' AND u.deleted_at IS NULL " +
            "   AND (:keyword = '' OR u.name ILIKE :like " +
            "        OR (replace(coalesce(g.name, ''), ' ', '') || replace(coalesce(s.name, ''), ' ', '')) ILIKE :like) " +
            "   AND (:status = 'ALL' OR u.status = :status) ";

    private static final RowMapper<AdminHouseholdDto.ItemDto> MAPPER = (rs, i) -> {
        String status = rs.getString("status");
        boolean approved = APPROVED.equals(status);
        LocalDateTime processed = dateTime(rs, "approved_at");
        return AdminHouseholdDto.ItemDto.builder()
                .userUuid(rs.getString("id"))
                .dong(rs.getString("dong"))
                .ho(rs.getString("ho"))
                .userName(rs.getString("name"))
                .birthDate(rs.getObject("birth_date", LocalDate.class))
                .mobileNumber(rs.getString("phone"))
                .userId(rs.getString("login_id"))
                .loginTypeCode(rs.getString("login_type"))
                .loginTypeName(rs.getString("login_type_name"))
                .householdRoleCode(rs.getString("household_role"))
                .householdRoleName(rs.getString("household_role_name"))
                .joinRouteCode(rs.getString("join_route"))
                .joinRouteName(rs.getString("join_route_name"))
                .statusCode(status)
                .statusName(rs.getString("status_name"))
                .joinDateTime(dateTime(rs, "created_at"))
                .approvedDateTime(approved ? processed : null)
                .rejectedDateTime(REJECTED.equals(status) ? processed : null)
                .rejectReason(rs.getString("reject_reason"))
                .expectedCredit(approved ? rs.getInt("expected_credit") : null)
                .totalCredit(approved ? rs.getInt("total_credit") : null)
                .participationCount(approved ? rs.getInt("participation_count") : null)
                .build();
    };

    private final NamedParameterJdbcTemplate jdbc;

    /** limit 이 null 이면 전부(엑셀 내려받기) */
    public List<AdminHouseholdDto.ItemDto> findAll(UUID siteUuid, String keyword, String status, Integer offset, Integer limit) {
        MapSqlParameterSource params = params(siteUuid, keyword, status);
        String sql =
                "SELECT u.id, u.name, u.birth_date, u.phone, u.login_id, u.login_type, u.join_route, u.status, u.household_role, " +
                "       (SELECT d.name FROM dr_code d WHERE d.type = 'HOUSEHOLD_ROLE' AND d.code = u.household_role) AS household_role_name, " +
                "       u.created_at, u.approved_at, u.reject_reason, " +
                "       " + DONG + " AS dong, " + HO + " AS ho, " +
                "       (SELECT d.name FROM dr_code d WHERE d.type = 'LOGIN_TYPE' AND d.code = u.login_type) AS login_type_name, " +
                "       (SELECT d.name FROM dr_code d WHERE d.type = 'JOIN_ROUTE' AND d.code = u.join_route) AS join_route_name, " +
                "       (SELECT d.name FROM dr_code d WHERE d.type = 'USER_STATUS' AND d.code = u.status) AS status_name, " +
                "       (SELECT coalesce(sum(c.amount), 0) FROM dr_credit c " +
                "         WHERE c.section_id = u.section_id AND c.status = 'SETTLING') AS expected_credit, " +
                "       (SELECT coalesce(sum(c.amount), 0) FROM dr_credit c " +
                "         WHERE c.section_id = u.section_id AND c.status IN ('WAITING', 'PAID')) AS total_credit, " +
                "       (SELECT count(*) FROM dr_event_participant p JOIN dr_event e ON e.id = p.event_id " +
                "         WHERE p.section_id = u.section_id AND e.status = 'ENDED') AS participation_count " +
                WHERE +
                " ORDER BY lpad(" + DONG + ", 10, '0'), lpad(" + HO + ", 10, '0'), u.created_at, u.id";
        if (limit != null) {
            sql += " LIMIT :limit OFFSET :offset";
            params.addValue("limit", limit).addValue("offset", offset);
        }
        return jdbc.query(sql, params, MAPPER);
    }

    public int count(UUID siteUuid, String keyword, String status) {
        Integer count = jdbc.queryForObject("SELECT count(*) " + WHERE, params(siteUuid, keyword, status), Integer.class);
        return count == null ? 0 : count;
    }

    /** 승인된 계정이 하나라도 있는 세대 수 */
    public int countJoinedHouseholds(UUID siteUuid) {
        Integer count = jdbc.queryForObject(
                "SELECT count(DISTINCT u.section_id) FROM dr_user u " +
                " WHERE u.place_id = :site AND u.role = 'MEMBER' AND u.deleted_at IS NULL AND u.status = 'APPROVED'",
                new MapSqlParameterSource("site", siteUuid), Integer.class);
        return count == null ? 0 : count;
    }

    /** 검색어는 이름 또는 동·호수의 일부. 띄어쓰기는 무시한다 */
    private static MapSqlParameterSource params(UUID siteUuid, String keyword, String status) {
        return new MapSqlParameterSource("site", siteUuid)
                .addValue("keyword", compact(keyword))
                .addValue("like", likePattern(keyword))
                .addValue("status", PENDING.equals(status) || APPROVED.equals(status) || REJECTED.equals(status) ? status : ALL);
    }

    static String compact(String keyword) {
        return keyword == null ? "" : keyword.replaceAll("\\s+", "");
    }

    /** %, _ 는 글자 그대로 찾는다 */
    static String likePattern(String keyword) {
        String escaped = compact(keyword).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }

    /** timestamptz 열을 한국 시간 LocalDateTime 으로 읽는다 */
    static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }
}
