package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Resident;
import com.companywe.communitydr.api.domain.Section;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.ResidentImportDto;
import com.companywe.communitydr.api.repository.ResidentRepository;
import com.companywe.communitydr.api.repository.SectionRepository;
import com.companywe.communitydr.api.repository.query.AdminResidentQueryRepository;
import com.companywe.communitydr.api.util.MobileNumberCipher;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminResidentServiceTest {
    private static final UUID SITE = UUID.randomUUID(), SECTION = UUID.randomUUID();

    private final ResidentRepository residentRepository = mock(ResidentRepository.class);
    private final SectionRepository sectionRepository = mock(SectionRepository.class);
    private final ResidentMatcher residentMatcher = mock(ResidentMatcher.class);
    private final OperatorSiteService operatorSiteService = mock(OperatorSiteService.class);
    private final HouseholdHeadGuard householdHeadGuard = mock(HouseholdHeadGuard.class);
    private final AdminResidentService service = new AdminResidentService(residentRepository, sectionRepository, residentMatcher,
            householdHeadGuard, mock(MobileNumberCipher.class), operatorSiteService, mock(AdminResidentQueryRepository.class));
    private final List<Resident> inList = new ArrayList<>();

    @BeforeEach
    void setUp() {
        Site site = mock(Site.class);
        when(site.getSiteUuid()).thenReturn(SITE);
        when(operatorSiteService.getSite()).thenReturn(site);
        Section section = mock(Section.class);
        when(section.getSectionUuid()).thenReturn(SECTION);
        when(sectionRepository.findHousehold(any(), anyString(), anyString())).thenReturn(Optional.of(section));
        when(residentRepository.findAllBySection_SectionUuidAndDelDateTimeIsNull(SECTION)).thenReturn(inList);
        when(residentMatcher.isSamePerson(any(Resident.class), anyString(), any(LocalDate.class)))
                .thenAnswer(call -> call.<Resident>getArgument(0).getResidentName().equals(call.getArgument(1)));
        when(householdHeadGuard.findHeadAccount(SECTION)).thenReturn(Optional.empty());
    }

    /** 이미 명단에 있는 사람 */
    private Resident listed(long id, String name, String householdRoleCode, String receiptMethodCode) {
        Resident resident = mock(Resident.class);
        when(resident.getResidentId()).thenReturn(id);
        when(resident.getResidentName()).thenReturn(name);
        when(resident.getHouseholdRoleCode()).thenReturn(householdRoleCode);
        when(resident.getReceiptMethodCode()).thenReturn(receiptMethodCode);
        inList.add(resident);
        return resident;
    }

    /** 이름, 구분, 접수방법만 다른 줄들 (모두 101동 201호) */
    private static ByteArrayInputStream file(String[]... people) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet();
            String[] headers = {"동", "호", "이름", "생년월일", "전화번호", "동의일", "구분", "접수방법"};
            Row header = sheet.createRow(0);
            for (int c = 0; c < headers.length; c++) header.createCell(c).setCellValue(headers[c]);
            for (int r = 0; r < people.length; r++) {
                String[] values = {"101", "201", people[r][0], "1985-03-15", "01012345678", null, people[r][1], people[r][2]};
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < values.length; c++) {
                    if (values[c] != null) row.createCell(c).setCellValue(values[c]);
                }
            }
            workbook.write(out);
            return new ByteArrayInputStream(out.toByteArray());
        }
    }

    private static List<String> results(ResidentImportDto dto) {
        return dto.getRows().stream().map(ResidentImportDto.RowDto::getResult).toList();
    }

    @SuppressWarnings("unchecked")
    private List<Resident> saved() {
        ArgumentCaptor<List<Resident>> captor = ArgumentCaptor.forClass(List.class);
        verify(residentRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    @Test
    void 구분과_접수방법을_함께_저장한다() throws IOException {
        ResidentImportDto dto = service.importResidents(file(new String[]{"김주민", "세대주", "오프라인"},
                new String[]{"이주민", "세대원", "온라인"}), true);

        assertEquals(List.of("ADD", "ADD"), results(dto));
        assertTrue(dto.getSaved());
        List<Resident> saved = saved();
        assertEquals("HEAD", saved.get(0).getHouseholdRoleCode());
        assertEquals("OFFLINE", saved.get(0).getReceiptMethodCode());
        assertEquals("MEMBER", saved.get(1).getHouseholdRoleCode());
        assertEquals("ONLINE", saved.get(1).getReceiptMethodCode());
    }

    @Test
    void 미리보기는_저장하지_않는다() throws IOException {
        ResidentImportDto dto = service.importResidents(file(new String[]{"김주민", "세대주", null}), false);

        assertEquals(List.of("ADD"), results(dto));
        assertFalse(dto.getSaved());
        verify(residentRepository, never()).saveAll(any());
    }

    @Test
    void 이미_명단에_있는_사람이_한_줄이라도_있으면_파일_전체를_저장하지_않는다() throws IOException {
        Resident resident = listed(1L, "김주민", null, null);

        ResidentImportDto dto = service.importResidents(file(new String[]{"김주민", "세대주", null},
                new String[]{"이주민", "세대원", null}), true);

        assertEquals(List.of("DUPLICATE", "ADD"), results(dto));
        assertEquals(1, dto.getDuplicateCount());
        assertFalse(dto.getSaved());
        verify(residentRepository, never()).saveAll(any());
        // 이미 있는 사람의 구분도 고치지 않는다
        verify(resident, never()).updateHousehold(any(), any());
    }

    @Test
    void 파일_안에서_같은_사람이_겹치면_파일_전체를_저장하지_않는다() throws IOException {
        ResidentImportDto dto = service.importResidents(file(new String[]{"김주민", "세대원", null},
                new String[]{"김주민", "세대원", null}), true);

        assertEquals(List.of("ADD", "DUPLICATE"), results(dto));
        assertFalse(dto.getSaved());
        verify(residentRepository, never()).saveAll(any());
    }

    @Test
    void 세대주가_있는_세대에_세대주를_또_올리면_파일_전체를_저장하지_않는다() throws IOException {
        listed(1L, "김주민", "HEAD", null);

        ResidentImportDto dto = service.importResidents(file(new String[]{"이주민", "세대주", null},
                new String[]{"박주민", "세대원", null}), true);

        assertEquals(List.of("ERROR", "ADD"), results(dto));
        assertEquals(1, dto.getErrorCount());
        assertFalse(dto.getSaved());
        verify(residentRepository, never()).saveAll(any());
    }

    @Test
    void 파일_안에서_세대주가_둘이면_아래_줄은_오류다() throws IOException {
        ResidentImportDto dto = service.importResidents(file(new String[]{"김주민", "세대주", null},
                new String[]{"이주민", "세대주", null}), true);

        assertEquals(List.of("ADD", "ERROR"), results(dto));
        assertFalse(dto.getSaved());
    }

    @Test
    void 명단에_없는_계정이_세대주로_가입해_있으면_세대주를_올릴_수_없다() throws IOException {
        when(householdHeadGuard.findHeadAccount(SECTION)).thenReturn(Optional.of(mock(Users.class)));

        ResidentImportDto dto = service.importResidents(file(new String[]{"김주민", "세대주", null},
                new String[]{"이주민", "세대원", null}), true);

        assertEquals(List.of("ERROR", "ADD"), results(dto));
        assertFalse(dto.getSaved());
    }

    @Test
    void 구분이나_접수방법을_잘못_적은_줄이_있으면_파일_전체를_저장하지_않는다() throws IOException {
        ResidentImportDto dto = service.importResidents(file(new String[]{"김주민", "가족", null},
                new String[]{"이주민", "세대원", null}), true);

        assertEquals(List.of("ERROR", "ADD"), results(dto));
        assertFalse(dto.getSaved());
        verify(residentRepository, never()).saveAll(any());
    }
}
