package com.companywe.communitydr.api.repository.query;

import com.companywe.communitydr.api.dto.AdminResidentDto;
import com.companywe.communitydr.api.util.MobileNumberCipher;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static com.companywe.communitydr.api.repository.query.AdminHouseholdQueryRepository.DONG;
import static com.companywe.communitydr.api.repository.query.AdminHouseholdQueryRepository.HO;

@Repository
@RequiredArgsConstructor
public class AdminResidentQueryRepository {
    public static final String ALL = "ALL", JOINED = "JOINED", NOT_JOINED = "NOT_JOINED";

    private static final String WHERE =
            "  FROM dr_resident r " +
            "  JOIN section s ON s.id = r.section_id " +
            "  JOIN section_group g ON g.id = s.group_id " +
            "  LEFT JOIN dr_user u ON u.id = r.user_id AND u.deleted_at IS NULL " +
            " WHERE g.place_id = :site AND r.deleted_at IS NULL " +
            "   AND (:keyword = '' OR r.name ILIKE :like " +
            "        OR (replace(g.name, ' ', '') || replace(s.name, ' ', '')) ILIKE :like) " +
            "   AND (:joined = 'ALL' OR (:joined = 'JOINED' AND u.id IS NOT NULL) " +
            "                        OR (:joined = 'NOT_JOINED' AND u.id IS NULL)) ";

    private final NamedParameterJdbcTemplate jdbc;
    private final MobileNumberCipher mobileNumberCipher;

    /** limit 이 null 이면 전부 */
    public List<AdminResidentDto> findAll(UUID siteUuid, String keyword, String joined, Integer offset, Integer limit) {
        MapSqlParameterSource params = params(siteUuid, keyword, joined);
        String sql =
                "SELECT r.id, r.name, r.birth_date, r.phone, r.consent_at, r.household_role, r.receipt_method, " +
                "       u.id AS user_uuid, u.login_id, " +
                "       " + DONG + " AS dong, " + HO + " AS ho " +
                WHERE +
                " ORDER BY lpad(" + DONG + ", 10, '0'), lpad(" + HO + ", 10, '0'), r.id";
        if (limit != null) {
            sql += " LIMIT :limit OFFSET :offset";
            params.addValue("limit", limit).addValue("offset", offset);
        }
        return jdbc.query(sql, params, mapper());
    }

    public int count(UUID siteUuid, String keyword, String joined) {
        Integer count = jdbc.queryForObject("SELECT count(*) " + WHERE, params(siteUuid, keyword, joined), Integer.class);
        return count == null ? 0 : count;
    }

    private RowMapper<AdminResidentDto> mapper() {
        return (rs, i) -> {
            LocalDateTime consent = AdminHouseholdQueryRepository.dateTime(rs, "consent_at");
            String userUuid = rs.getString("user_uuid");
            return AdminResidentDto.builder()
                    .residentId(rs.getLong("id"))
                    .dong(rs.getString("dong"))
                    .ho(rs.getString("ho"))
                    .residentName(rs.getString("name"))
                    .birthDate(rs.getObject("birth_date", LocalDate.class))
                    .mobileNumber(mobileNumberCipher.decrypt(rs.getString("phone")))
                    .consentDate(consent == null ? null : consent.toLocalDate())
                    .householdRoleCode(rs.getString("household_role"))
                    .receiptMethodCode(rs.getString("receipt_method"))
                    .joined(userUuid != null)
                    .userUuid(userUuid)
                    .userId(rs.getString("login_id"))
                    .build();
        };
    }

    /** 전화번호는 암호화돼 있어 검색하지 못한다 */
    private static MapSqlParameterSource params(UUID siteUuid, String keyword, String joined) {
        return new MapSqlParameterSource("site", siteUuid)
                .addValue("keyword", AdminHouseholdQueryRepository.compact(keyword))
                .addValue("like", AdminHouseholdQueryRepository.likePattern(keyword))
                .addValue("joined", JOINED.equals(joined) || NOT_JOINED.equals(joined) ? joined : ALL);
    }
}
