package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.Resident;
import com.companywe.communitydr.api.domain.Section;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.AdminResidentDto;
import com.companywe.communitydr.api.dto.PagingResponseDto;
import com.companywe.communitydr.api.dto.ResidentImportDto;
import com.companywe.communitydr.api.dto.ResidentRequestDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.ResidentRepository;
import com.companywe.communitydr.api.repository.SectionRepository;
import com.companywe.communitydr.api.repository.query.AdminResidentQueryRepository;
import com.companywe.communitydr.api.util.BirthDate;
import com.companywe.communitydr.api.util.MobileNumberCipher;
import com.companywe.communitydr.api.util.ResidentExcelReader;
import com.companywe.xergy.commons.Pagination;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** 운영자의 사전 등록 명단 관리. 명단은 정보제공 동의를 받은 주민을 관리사무소가 미리 넣어 두는 자료다 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminResidentService {
    /** dr_resident.name 의 길이 */
    private static final int NAME_MAX = 20;
    /** 엑셀 올리기의 줄별 결과 */
    private static final String IMPORT_ADD = "ADD", IMPORT_DUPLICATE = "DUPLICATE", IMPORT_ERROR = "ERROR";
    private static final Set<String> HOUSEHOLD_ROLES = Set.of(CommCd.HouseholdRole.HEAD, CommCd.HouseholdRole.MEMBER);
    private static final Set<String> RECEIPT_METHODS = Set.of(CommCd.ReceiptMethod.OFFLINE, CommCd.ReceiptMethod.ONLINE);
    private static final String HEAD_EXISTS = "이 세대에는 세대주가 이미 있습니다 (세대주는 세대당 1명).";

    private final ResidentRepository residentRepository;
    private final SectionRepository sectionRepository;
    private final ResidentMatcher residentMatcher;
    private final HouseholdHeadGuard householdHeadGuard;
    private final MobileNumberCipher mobileNumberCipher;
    private final OperatorSiteService operatorSiteService;
    private final AdminResidentQueryRepository adminResidentQueryRepository;

    public PagingResponseDto<List<AdminResidentDto>> getResidents(String keyword, String joined, Pagination pagination) {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        return new PagingResponseDto<>(
                adminResidentQueryRepository.findAll(siteUuid, keyword, joined, pagination.getOffset(), pagination.getLimit()),
                adminResidentQueryRepository.count(siteUuid, keyword, joined));
    }

    @Transactional
    public AdminResidentDto createResident(ResidentRequestDto request) {
        validate(request);
        if (isBlank(request.getDong()) || isBlank(request.getHo())) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
        Section section = findSection(request.getDong(), request.getHo());
        checkDuplicated(section.getSectionUuid(), null, request);
        checkHead(section.getSectionUuid(), null, request.getHouseholdRoleCode());

        Resident resident = residentRepository.save(Resident.builder()
                .section(section)
                .residentName(request.getResidentName().trim())
                .birthDate(request.getBirthDate())
                .mobileNumber(encrypt(request.getMobileNumber()))
                .consentDateTime(consentDateTime(request))
                .householdRoleCode(blankToNull(request.getHouseholdRoleCode()))
                .receiptMethodCode(blankToNull(request.getReceiptMethodCode()))
                .build());
        return toDto(resident);
    }

    /** dong·ho 가 오면 세대도 바로잡고, 둘 다 비어 있으면 그대로 둔다. 가입한 계정이 연결된 줄은 세대를 바꿀 수 없다(계정의 세대와 어긋난다) */
    @Transactional
    public AdminResidentDto updateResident(Long residentId, ResidentRequestDto request) {
        validate(request);
        Resident resident = findResident(residentId);

        Section section = resident.getSection();
        boolean dongGiven = !isBlank(request.getDong()), hoGiven = !isBlank(request.getHo());
        if (dongGiven != hoGiven) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
        if (dongGiven) {
            section = findSection(request.getDong(), request.getHo());
        }
        boolean sectionChanged = !section.getSectionUuid().equals(resident.getSection().getSectionUuid());
        if (sectionChanged && isJoined(resident)) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
        // 겹치는 줄은 옮겨 갈 세대에서 찾는다
        checkDuplicated(section.getSectionUuid(), residentId, request);
        checkHead(section.getSectionUuid(), resident, request.getHouseholdRoleCode());

        resident.update(request.getResidentName().trim(), request.getBirthDate(), encrypt(request.getMobileNumber()), consentDateTime(request));
        updateHousehold(resident, blankToNull(request.getHouseholdRoleCode()), blankToNull(request.getReceiptMethodCode()));
        if (sectionChanged) {
            resident.updateSection(section);
        }
        return toDto(resident);
    }

    /** 이미 가입한 계정은 그대로 남는다(승인이 취소되지 않는다) */
    @Transactional
    public void deleteResident(Long residentId) {
        findResident(residentId).delete();
    }

    /**
     * save 가 false 면 저장하지 않고 줄마다 결과만 돌려준다(미리보기).
     * 겹치는 줄(이미 명단에 있음, 파일 안에서 겹침)이나 오류 줄이 하나라도 있으면 파일 전체를 저장하지 않는다 (saved 가 false 로 돌아간다).
     * 세대주는 세대당 1명이라 위에서부터 차례로 본다.
     */
    @Transactional
    public ResidentImportDto importResidents(InputStream in, boolean save) {
        List<ResidentExcelReader.ResidentRow> rows;
        try {
            rows = ResidentExcelReader.read(in);
        } catch (ResidentExcelReader.InvalidFileException e) {
            return ResidentImportDto.builder().saved(false).fileError(e.getMessage())
                    .total(0).addCount(0).duplicateCount(0).errorCount(0).rows(List.of()).build();
        }

        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        Map<String, Optional<Section>> sections = new HashMap<>();
        Map<UUID, List<Resident>> existing = new HashMap<>();
        Set<String> inFile = new HashSet<>();
        // 세대주가 이미 있는 세대 (명단, 가입한 계정, 파일의 위쪽 줄)
        Map<UUID, Boolean> heads = new HashMap<>();
        List<ResidentImportDto.RowDto> results = new ArrayList<>();
        List<Resident> toSave = new ArrayList<>();
        int duplicate = 0, error = 0;

        for (ResidentExcelReader.ResidentRow row : rows) {
            String result = IMPORT_ADD, message = null;
            Section section = null;
            if (row.error() != null) {
                result = IMPORT_ERROR;
                message = row.error();
            } else {
                section = sections.computeIfAbsent(row.dong() + "/" + row.ho(), key -> sectionRepository
                        .findHousehold(siteUuid, row.dong() + Section.DONG_SUFFIX, row.ho() + Section.HO_SUFFIX)).orElse(null);
                if (section == null) {
                    result = IMPORT_ERROR;
                    message = row.dong() + "동 " + row.ho() + "호를 찾을 수 없습니다.";
                } else {
                    UUID sectionUuid = section.getSectionUuid();
                    List<Resident> same = existing.computeIfAbsent(sectionUuid,
                            uuid -> residentRepository.findAllBySection_SectionUuidAndDelDateTimeIsNull(uuid));
                    boolean inList = same.stream().anyMatch(r -> residentMatcher.isSamePerson(r, row.residentName(), row.birthDate()));
                    boolean isHead = CommCd.HouseholdRole.HEAD.equals(row.householdRoleCode());
                    if (inList || !inFile.add(sectionUuid + "/" + row.residentName().replaceAll("\\s+", "") + "/" + row.birthDate())) {
                        result = IMPORT_DUPLICATE;
                        message = inList ? "이미 명단에 있습니다." : "파일 안에서 위의 줄과 겹칩니다.";
                    } else if (isHead && heads.computeIfAbsent(sectionUuid, uuid -> hasHead(same, uuid))) {
                        result = IMPORT_ERROR;
                        message = HEAD_EXISTS;
                    } else if (isHead) {
                        heads.put(sectionUuid, true);
                    }
                }
            }

            if (IMPORT_ADD.equals(result)) {
                toSave.add(Resident.builder()
                        .section(section)
                        .residentName(row.residentName())
                        .birthDate(row.birthDate())
                        .mobileNumber(encrypt(row.mobileNumber()))
                        .consentDateTime(row.consentDate() == null ? null : row.consentDate().atStartOfDay())
                        .householdRoleCode(row.householdRoleCode())
                        .receiptMethodCode(row.receiptMethodCode())
                        .build());
            } else if (IMPORT_DUPLICATE.equals(result)) {
                duplicate++;
            } else {
                error++;
            }
            results.add(new ResidentImportDto.RowDto(row.rowNo(), row.dong(), row.ho(), row.residentName(), row.birthDate(),
                    ResidentMatcher.formatMobile(row.mobileNumber()), row.consentDate(),
                    row.householdRoleCode(), row.receiptMethodCode(), result, message));
        }

        boolean saved = save && duplicate == 0 && error == 0 && !toSave.isEmpty();
        if (saved) {
            residentRepository.saveAll(toSave);
        }
        return ResidentImportDto.builder().saved(saved).total(rows.size())
                .addCount(toSave.size()).duplicateCount(duplicate).errorCount(error).rows(results).build();
    }

    private Section findSection(String dong, String ho) {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        return sectionRepository
                .findHousehold(siteUuid, dong.trim() + Section.DONG_SUFFIX, ho.trim() + Section.HO_SUFFIX)
                .orElseThrow(() -> new UserException(ErrorCode.NOT_FOUND_HOUSEHOLD));
    }

    private Resident findResident(Long residentId) {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        return residentRepository.findByResidentIdAndDelDateTimeIsNull(residentId)
                .filter(resident -> siteUuid.equals(resident.getSection().getSite().getSiteUuid()))
                .orElseThrow(() -> new UserException(ErrorCode.NOT_FOUND_RESIDENT));
    }

    /** 같은 세대에 이름과 생년월일이 같은 줄이 있으면 안 된다 (selfId 는 고치는 줄 자신) */
    private void checkDuplicated(UUID sectionUuid, Long selfId, ResidentRequestDto request) {
        boolean duplicated = residentRepository.findAllBySection_SectionUuidAndDelDateTimeIsNull(sectionUuid).stream()
                .filter(resident -> !resident.getResidentId().equals(selfId))
                .anyMatch(resident -> residentMatcher.isSamePerson(resident, request.getResidentName(), request.getBirthDate()));
        if (duplicated) {
            throw new UserException(ErrorCode.DUPLICATED_RESIDENT);
        }
    }

    /** 세대주는 세대당 1명. 명단의 다른 줄과 가입한 다른 계정을 함께 본다 (self 는 고치는 줄 자신, 새 줄이면 null) */
    private void checkHead(UUID sectionUuid, Resident self, String householdRoleCode) {
        if (!CommCd.HouseholdRole.HEAD.equals(householdRoleCode)) return;
        Long selfId = self == null ? null : self.getResidentId();
        UUID selfUserUuid = self != null && isJoined(self) ? self.getUser().getUserUuid() : null;
        if (householdHeadGuard.hasOtherHead(sectionUuid, selfId, selfUserUuid)) {
            throw new UserException(ErrorCode.DUPLICATED_HOUSEHOLD_HEAD);
        }
    }

    /** 가입한 계정이 연결된 줄은 계정의 구분도 같이 바꾼다 (구분을 비우면 계정은 그대로 둔다) */
    private void updateHousehold(Resident resident, String householdRoleCode, String receiptMethodCode) {
        resident.updateHousehold(householdRoleCode, receiptMethodCode);
        if (householdRoleCode != null && isJoined(resident)) {
            resident.getUser().updateHouseholdRole(householdRoleCode);
        }
    }

    /** 세대에 세대주가 있는지: 명단의 줄과 가입한 계정을 함께 본다 */
    private boolean hasHead(List<Resident> residents, UUID sectionUuid) {
        return residents.stream().anyMatch(resident -> CommCd.HouseholdRole.HEAD.equals(resident.getHouseholdRoleCode()))
                || householdHeadGuard.findHeadAccount(sectionUuid).isPresent();
    }

    /** 이름과 생년월일이 있어야 가입할 때 대조할 수 있다 */
    private static void validate(ResidentRequestDto request) {
        if (request == null || isBlank(request.getResidentName()) || request.getResidentName().trim().length() > NAME_MAX
                || !BirthDate.isValid(request.getBirthDate(), LocalDate.now())
                || MobileNumberCipher.normalize(request.getMobileNumber()).isEmpty()
                || (!isBlank(request.getHouseholdRoleCode()) && !HOUSEHOLD_ROLES.contains(request.getHouseholdRoleCode()))
                || (!isBlank(request.getReceiptMethodCode()) && !RECEIPT_METHODS.contains(request.getReceiptMethodCode()))) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
    }

    private String encrypt(String mobileNumber) {
        return mobileNumberCipher.encrypt(ResidentMatcher.formatMobile(mobileNumber));
    }

    private static LocalDateTime consentDateTime(ResidentRequestDto request) {
        return request.getConsentDate() == null ? null : request.getConsentDate().atStartOfDay();
    }

    private static boolean isJoined(Resident resident) {
        Users user = resident.getUser();
        return user != null && !user.isDeleted();
    }

    private AdminResidentDto toDto(Resident resident) {
        Users user = resident.getUser();
        boolean joined = isJoined(resident);
        return AdminResidentDto.builder()
                .residentId(resident.getResidentId())
                .dong(resident.getSection().getDong())
                .ho(resident.getSection().getHo())
                .residentName(resident.getResidentName())
                .birthDate(resident.getBirthDate())
                .mobileNumber(mobileNumberCipher.decrypt(resident.getMobileNumber()))
                .consentDate(resident.getConsentDateTime() == null ? null : resident.getConsentDateTime().toLocalDate())
                .householdRoleCode(resident.getHouseholdRoleCode())
                .receiptMethodCode(resident.getReceiptMethodCode())
                .joined(joined)
                .userUuid(joined ? user.getUserUuid().toString() : null)
                .userId(joined ? user.getUserId() : null)
                .build();
    }

    private static String blankToNull(String value) {
        return isBlank(value) ? null : value;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
