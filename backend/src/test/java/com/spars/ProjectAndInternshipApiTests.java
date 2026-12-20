package com.spars;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spars.dto.InternshipDto;
import com.spars.dto.StudentProjectDto;
import com.spars.dto.StudentRegisterRequest;
import com.spars.entity.Internship;
import com.spars.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ProjectAndInternshipApiTests {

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
        StudentRegisterRequest reg = new StudentRegisterRequest("Project Dev", "projectdev@example.com", "Password@123", "9998887776");
        String res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        this.studentId = objectMapper.readTree(res).get("id").asLong();
        this.token = objectMapper.readTree(res).get("token").asText();
    }

    @Test
    void testProjectCreateListAndDelete() throws Exception {
        StudentProjectDto project = new StudentProjectDto(null, "E-Commerce System", "Java, Spring, MySQL", "Full stack web store", "https://github.com/test/store");

        String createdRes = mockMvc.perform(post("/api/students/" + studentId + "/projects")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(project)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.projectName").value("E-Commerce System"))
                .andReturn().getResponse().getContentAsString();

        Long projectId = objectMapper.readTree(createdRes).get("id").asLong();

        mockMvc.perform(get("/api/students/" + studentId + "/projects")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].projectName").value("E-Commerce System"));

        mockMvc.perform(delete("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/students/" + studentId + "/projects")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void testInternshipAndCertificateUploadRejectsDisallowedFileType() throws Exception {
        InternshipDto intern = new InternshipDto(null, "Cloud DevOps Intern", Internship.InternshipType.VIRTUAL, null);

        String internRes = mockMvc.perform(post("/api/students/" + studentId + "/internships")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(intern)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long internshipId = objectMapper.readTree(internRes).get("id").asLong();

        // 1. Upload disallowed file (.exe)
        MockMultipartFile disallowedFile = new MockMultipartFile(
                "file", "script.exe", "application/x-msdownload", "executable binary content".getBytes()
        );

        mockMvc.perform(multipart("/api/internships/" + internshipId + "/certificate")
                        .file(disallowedFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Disallowed file type. Allowed: PDF, PNG, JPG, JPEG"));

        // 2. Upload valid file (.pdf)
        MockMultipartFile validFile = new MockMultipartFile(
                "file", "certificate.pdf", "application/pdf", "%PDF-1.4 sample certificate document".getBytes()
        );

        mockMvc.perform(multipart("/api/internships/" + internshipId + "/certificate")
                        .file(validFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.certificateStorageKey").isNotEmpty());
    }

    @Test
    void testCertificateUploadRejectsSpoofedMagicBytes() throws Exception {
        InternshipDto intern = new InternshipDto(null, "Security Intern", Internship.InternshipType.PHYSICAL, null);

        String internRes = mockMvc.perform(post("/api/students/" + studentId + "/internships")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(intern)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long internshipId = objectMapper.readTree(internRes).get("id").asLong();

        // Disguised script file with .pdf extension
        MockMultipartFile spoofedPdf = new MockMultipartFile(
                "file", "malicious.pdf", "application/pdf", "<script>alert('pwned')</script>".getBytes()
        );

        mockMvc.perform(multipart("/api/internships/" + internshipId + "/certificate")
                        .file(spoofedPdf)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("HTML/XML/PHP script files are strictly prohibited"));

        // Disguised PE executable with .pdf extension
        byte[] exeBytes = new byte[]{0x4D, 0x5A, 0x00, 0x01, 0x02, 0x03};
        MockMultipartFile exeDisguised = new MockMultipartFile(
                "file", "evil.pdf", "application/pdf", exeBytes
        );

        mockMvc.perform(multipart("/api/internships/" + internshipId + "/certificate")
                        .file(exeDisguised)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Executable files (PE/EXE) are strictly prohibited"));
    }

    @Test
    void testCertificateDownloadAndReplacementCleanup() throws Exception {
        InternshipDto intern = new InternshipDto(null, "Frontend Intern", Internship.InternshipType.PHYSICAL, null);

        String internRes = mockMvc.perform(post("/api/students/" + studentId + "/internships")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(intern)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long internshipId = objectMapper.readTree(internRes).get("id").asLong();

        // 1. Upload initial valid certificate
        MockMultipartFile pdfFile1 = new MockMultipartFile(
                "file", "initial_cert.pdf", "application/pdf", "%PDF-1.4 initial certificate document".getBytes()
        );

        String uploadRes1 = mockMvc.perform(multipart("/api/internships/" + internshipId + "/certificate")
                        .file(pdfFile1)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String key1 = objectMapper.readTree(uploadRes1).get("certificateStorageKey").asText();
        org.junit.jupiter.api.Assertions.assertNotNull(key1);

        // 2. Download certificate
        mockMvc.perform(get("/api/internships/" + internshipId + "/certificate")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PDF));

        // 3. Upload replacement certificate (PNG)
        byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00};
        MockMultipartFile pngFile2 = new MockMultipartFile(
                "file", "new_cert.png", "image/png", pngBytes
        );

        String uploadRes2 = mockMvc.perform(multipart("/api/internships/" + internshipId + "/certificate")
                        .file(pngFile2)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String key2 = objectMapper.readTree(uploadRes2).get("certificateStorageKey").asText();
        org.junit.jupiter.api.Assertions.assertNotEquals(key1, key2);

        // 4. Delete internship cleans up
        mockMvc.perform(delete("/api/internships/" + internshipId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }
}
