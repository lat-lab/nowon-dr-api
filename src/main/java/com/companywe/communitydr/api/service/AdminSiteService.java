package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.PermissionCd;
import com.companywe.communitydr.api.domain.Notice;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.dto.AdminSiteInfoDto;
import com.companywe.communitydr.api.dto.NoticeDto;
import com.companywe.communitydr.api.dto.NoticeRequestDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.repository.NoticeRepository;
import com.companywe.communitydr.api.repository.SectionRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 운영자 기타 화면 (REQ-17-01): 건물 기본 정보, 문의, 공지사항 추가·수정·삭제 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminSiteService {
    private static final int TITLE_MAX = 100;

    private final OperatorSiteService operatorSiteService;
    private final SiteDrConfigRepository siteDrConfigRepository;
    private final SectionRepository sectionRepository;
    private final UsersRepository usersRepository;
    private final NoticeRepository noticeRepository;

    public AdminSiteInfoDto getSiteInfo() {
        Site site = operatorSiteService.getSite();
        SiteDrConfig config = siteDrConfigRepository.findById(site.getSiteUuid()).orElse(null);
        // 건물(기존 place)에는 주소와 상세 주소만 있다
        String address = Stream.of(site.getAddress(), site.getAddress2())
                .filter(part -> part != null && !part.isBlank())
                .collect(Collectors.joining(" "));
        return AdminSiteInfoDto.builder()
                .siteName(site.getSiteName())
                .address(address)
                .householdCount((int) sectionRepository.countHouseholds(site.getSiteUuid()))
                .managers(usersRepository.findOperatorsBySite(site.getSiteUuid(), PermissionCd.BUILDING_ADMIN.name()).stream()
                        .map(user -> new AdminSiteInfoDto.ManagerDto(user.getUserName(), user.getMobileNumber()))
                        .toList())
                .inquiryName(config == null ? null : config.getInquiryName())
                .inquiryTel(config == null ? null : config.getInquiryTel())
                .inquiryEmail(config == null ? null : config.getInquiryEmail())
                .build();
    }

    public List<NoticeDto> getNotices() {
        return noticeRepository.findAllBySite_SiteUuidAndDelDateTimeIsNullOrderByNoticeIdDesc(operatorSiteService.getSite().getSiteUuid())
                .stream()
                .map(notice -> toDto(notice, false))
                .toList();
    }

    public NoticeDto getNotice(Long noticeId) {
        return toDto(findNotice(noticeId), true);
    }

    @Transactional
    public NoticeDto createNotice(NoticeRequestDto request) {
        validate(request);
        Notice notice = noticeRepository.save(Notice.builder()
                .site(operatorSiteService.getSite())
                .title(request.getTitle().trim())
                .content(request.getContent().trim())
                .build());
        return toDto(notice, true);
    }

    @Transactional
    public NoticeDto updateNotice(Long noticeId, NoticeRequestDto request) {
        validate(request);
        Notice notice = findNotice(noticeId);
        notice.update(request.getTitle().trim(), request.getContent().trim());
        return toDto(notice, true);
    }

    @Transactional
    public void deleteNotice(Long noticeId) {
        findNotice(noticeId).delete();
    }

    private Notice findNotice(Long noticeId) {
        return noticeRepository.findByNoticeIdAndSite_SiteUuidAndDelDateTimeIsNull(noticeId, operatorSiteService.getSite().getSiteUuid())
                .orElseThrow(() -> new CommonException(ErrorCode.NOT_FOUND_NOTICE));
    }

    private static void validate(NoticeRequestDto request) {
        if (request == null || request.getTitle() == null || request.getTitle().isBlank()
                || request.getTitle().trim().length() > TITLE_MAX
                || request.getContent() == null || request.getContent().isBlank()) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
    }

    private static NoticeDto toDto(Notice notice, boolean withContent) {
        return NoticeDto.builder()
                .noticeId(notice.getNoticeId())
                .title(notice.getTitle())
                .content(withContent ? notice.getContent() : null)
                .createdDate(notice.getCrtDateTime() == null ? null : notice.getCrtDateTime().toLocalDate())
                .build();
    }
}
