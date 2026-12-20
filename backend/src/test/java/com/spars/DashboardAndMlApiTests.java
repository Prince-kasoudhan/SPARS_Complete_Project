package com.spars;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spars.dto.*;
import com.spars.entity.Internship;
import com.spars.entity.SkillProfile;
import com.spars.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DashboardAndMlApiTests {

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
        StudentRegisterRequest reg = new StudentRegisterRequest("Dashboard Student", "dashboard.student@example.com", "Password@123", "9112233445");
        String res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        this.studentId = objectMapper.readTree(res).get("id").asLong();
        this.token = objectMapper.readTree(res).get("token").asText();
    }

    @Test
    void testDashboardUsesPersistedProfileData() throws Exception {
        // 1. Populate Academic Record
        AcademicRecordDto academic = new AcademicRecordDto(null, true, 91.0, "Science", false, null, 8.8, 8.5, 0);
        mockMvc.perform(put("/api/students/" + studentId + "/academic")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(academic)))
                .andExpect(status().isOk());

        // 2. Populate Skills Profile
        SkillProfileDto skills = new SkillProfileDto(null, true, "https://leetcode.com/u/dash", 180, "Java, Spring, React, SQL", SkillProfile.SkillLevel.ADVANCED);
        mockMvc.perform(put("/api/students/" + studentId + "/skills")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(skills)))
                .andExpect(status().isOk());

        // 3. Populate Project
        StudentProjectDto project = new StudentProjectDto(null, "SPARS Dashboard", "React, Java", "Full analytics system", "https://github.com/spars/dash");
        mockMvc.perform(post("/api/students/" + studentId + "/projects")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(project)))
                .andExpect(status().isCreated());

        // 4. Populate Internship
        InternshipDto internship = new InternshipDto(null, "Software Engineering Internship", Internship.InternshipType.PHYSICAL, null);
        mockMvc.perform(post("/api/students/" + studentId + "/internships")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(internship)))
                .andExpect(status().isCreated());

        // 5. Query Dashboard and verify persisted values match exactly
        mockMvc.perform(get("/api/students/" + studentId + "/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.student.fullName").value("Dashboard Student"))
                .andExpect(jsonPath("$.academicRecord.lastAcademicYearCgpa").value(8.5))
                .andExpect(jsonPath("$.skillProfile.leetCodeQuestionsSolved").value(180))
                .andExpect(jsonPath("$.projects[0].projectName").value("SPARS Dashboard"))
                .andExpect(jsonPath("$.internships[0].internshipName").value("Software Engineering Internship"))
                .andExpect(jsonPath("$.metrics.cgpa").value(8.5))
                .andExpect(jsonPath("$.metrics.leetcodeSolved").value(180))
                .andExpect(jsonPath("$.metrics.projectCount").value(1))
                .andExpect(jsonPath("$.metrics.internshipCount").value(1))
                .andExpect(jsonPath("$.analysis.performance_index").isNumber())
                .andExpect(jsonPath("$.analysis.recommendations").isArray());
    }

    @Test
    void testDirectAnalyzeEndpoint() throws Exception {
        mockMvc.perform(post("/api/students/" + studentId + "/analyze")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.performance_index").isNumber())
                .andExpect(jsonPath("$.recommendations").isArray());
    }

    @Test
    void testOnlyAdminsCanTrainMlRiskModel() throws Exception {
        mockMvc.perform(post("/api/admin/ml/risk/train-demo")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void testRiskPredictionValidatesAcademicInput() throws Exception {
        mockMvc.perform(post("/api/ml/risk/predict")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "last_semester_sgpa": 12,
                                  "last_academic_year_cgpa": 7,
                                  "attendance_percentage": 80,
                                  "active_backlogs": 0
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testOnlyAdminsCanTrainPlacementModel() throws Exception {
        mockMvc.perform(post("/api/admin/ml/placement/train")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void testPlacementPredictionValidatesDatasetFeatureRanges() throws Exception {
        mockMvc.perform(post("/api/ml/placement/predict")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "study_hours": 25,
                                  "attendance": 75,
                                  "sleep_hours": 7,
                                  "internet_usage": 4,
                                  "assignments_completed": 10,
                                  "previous_score": 80
                                }
                                """))
                .andExpect(status().isBadRequest());
    }
}
