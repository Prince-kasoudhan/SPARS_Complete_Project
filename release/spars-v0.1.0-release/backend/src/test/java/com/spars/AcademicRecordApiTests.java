package com.spars;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spars.dto.AcademicRecordDto;
import com.spars.dto.StudentRegisterRequest;
import com.spars.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AcademicRecordApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StudentRepository studentRepo;

    @Autowired
    private com.spars.repository.AcademicRecordRepository academicRepo;

    @Autowired
    private com.spars.repository.SkillProfileRepository skillRepo;

    @Autowired
    private com.spars.repository.StudentProjectRepository projectRepo;

    @Autowired
    private com.spars.repository.InternshipRepository internshipRepo;

    @Autowired
    private ObjectMapper objectMapper;

    private Long studentId;
    private String token;

    @BeforeEach
    void setup() throws Exception {
        academicRepo.deleteAll();
        skillRepo.deleteAll();
        projectRepo.deleteAll();
        internshipRepo.deleteAll();
        studentRepo.deleteAll();
        StudentRegisterRequest reg = new StudentRegisterRequest("Test Scholar", "scholar@example.com", "Password@123", "1234567890");
        String res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        this.studentId = objectMapper.readTree(res).get("id").asLong();
        this.token = objectMapper.readTree(res).get("token").asText();
    }

    @Test
    void testAcademicPercentageOver100IsRejected() throws Exception {
        AcademicRecordDto dto = new AcademicRecordDto(null, true, 105.0, "Science", false, null, 8.5, 8.2, 0);

        mockMvc.perform(put("/api/students/" + studentId + "/academic")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.class12Percentage").exists());
    }

    @Test
    void testCgpaOver10IsRejected() throws Exception {
        AcademicRecordDto dto = new AcademicRecordDto(null, true, 92.0, "Science", false, null, 8.5, 11.2, 0);

        mockMvc.perform(put("/api/students/" + studentId + "/academic")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.lastAcademicYearCgpa").exists());
    }

    @Test
    void testNegativeBacklogsIsRejected() throws Exception {
        AcademicRecordDto dto = new AcademicRecordDto(null, true, 88.0, "Science", false, null, 7.5, 7.2, -2);

        mockMvc.perform(put("/api/students/" + studentId + "/academic")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.activeBacklogs").exists());
    }

    @Test
    void testValidAcademicUpsertAndGet() throws Exception {
        AcademicRecordDto dto = new AcademicRecordDto(null, true, 89.5, "Science", false, "", 8.4, 8.6, 0);

        mockMvc.perform(put("/api/students/" + studentId + "/academic")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.class12Percentage").value(89.5))
                .andExpect(jsonPath("$.lastAcademicYearCgpa").value(8.6));

        mockMvc.perform(get("/api/students/" + studentId + "/academic")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.class12Percentage").value(89.5))
                .andExpect(jsonPath("$.lastAcademicYearCgpa").value(8.6));
    }

    @Test
    void testAttendanceOver100IsRejected() throws Exception {
        AcademicRecordDto dto = new AcademicRecordDto(
                null,
                "scholar@college.edu.in",
                false,
                true,
                88.0,
                "Science",
                false,
                null,
                null,
                8.2,
                8.4,
                105.0, // Invalid attendance > 100
                0
        );

        mockMvc.perform(put("/api/students/" + studentId + "/academic")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.attendancePercentage").exists());
    }

    @Test
    void testInvalidCollegeEmailFormatIsRejected() throws Exception {
        AcademicRecordDto dto = new AcademicRecordDto(
                null,
                "not-an-email", // Invalid email format
                false,
                true,
                88.0,
                "Science",
                false,
                null,
                null,
                8.2,
                8.4,
                85.0,
                0
        );

        mockMvc.perform(put("/api/students/" + studentId + "/academic")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.collegeEmail").exists());
    }

    @Test
    void testLateralStudentWithDiplomaBranchAndAttendanceSucceeds() throws Exception {
        AcademicRecordDto dto = new AcademicRecordDto(
                null,
                "scholar.lateral@college.edu.in",
                true, // Lateral Student
                false, // Class 12 optional / not completed
                null,
                null,
                true, // Diploma completed
                "Computer Science & Engineering (CSE)",
                "Computer Science & Engineering (CSE)",
                9.1,
                8.9,
                92.5,
                0
        );

        mockMvc.perform(put("/api/students/" + studentId + "/academic")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isLateralStudent").value(true))
                .andExpect(jsonPath("$.diplomaBranch").value("Computer Science & Engineering (CSE)"))
                .andExpect(jsonPath("$.attendancePercentage").value(92.5))
                .andExpect(jsonPath("$.collegeEmail").value("scholar.lateral@college.edu.in"));
    }

    @Test
    void testPerfectTenSgpaAndCgpaSucceeds() throws Exception {
        AcademicRecordDto dto = new AcademicRecordDto(
                null,
                "scholar.ten@college.edu.in",
                false,
                true,
                99.0,
                "Science",
                false,
                null,
                null,
                10.0, // Perfect SGPA
                10.0, // Perfect CGPA
                98.0,
                0
        );

        mockMvc.perform(put("/api/students/" + studentId + "/academic")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastSemesterSgpa").value(10.0))
                .andExpect(jsonPath("$.lastAcademicYearCgpa").value(10.0));
    }
}

