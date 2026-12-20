package com.spars.service;

import com.spars.dto.InternshipDto;
import com.spars.entity.Internship;
import com.spars.entity.Student;
import com.spars.exception.BadRequestException;
import com.spars.exception.ResourceNotFoundException;
import com.spars.repository.InternshipRepository;
import com.spars.repository.StudentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class InternshipService {

    private final InternshipRepository internshipRepo;
    private final StudentRepository studentRepo;
    private final Path uploadDir;

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".pdf", ".png", ".jpg", ".jpeg");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/png",
            "image/jpeg",
            "image/jpg"
    );

    public InternshipService(
            InternshipRepository internshipRepo,
            StudentRepository studentRepo,
            @Value("${spars.upload.dir:./uploads/certificates}") String uploadPath
    ) {
        this.internshipRepo = internshipRepo;
        this.studentRepo = studentRepo;
        this.uploadDir = Paths.get(uploadPath).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.uploadDir);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to create certificate upload directory", e);
        }
    }

    @Transactional(readOnly = true)
    public List<InternshipDto> listByStudentId(Long studentId) {
        if (!studentRepo.existsById(studentId)) {
            throw new ResourceNotFoundException("Student not found: " + studentId);
        }
        return internshipRepo.findByStudentId(studentId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public InternshipDto create(Long studentId, InternshipDto dto) {
        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        Internship internship = new Internship();
        internship.setStudent(student);
        internship.setInternshipName(dto.internshipName().trim());
        internship.setInternshipType(dto.internshipType());
        internship.setCertificateStorageKey(null);

        Internship saved = internshipRepo.save(internship);
        return toDto(saved);
    }

    @Transactional
    public InternshipDto update(Long internshipId, Long studentId, InternshipDto dto) {
        Internship internship = internshipRepo.findById(internshipId)
                .orElseThrow(() -> new ResourceNotFoundException("Internship not found: " + internshipId));

        if (studentId != null && !internship.getStudent().getId().equals(studentId)) {
            throw new ResourceNotFoundException("Internship not found for student: " + internshipId);
        }

        internship.setInternshipName(dto.internshipName().trim());
        internship.setInternshipType(dto.internshipType());
        Internship updated = internshipRepo.save(internship);
        return toDto(updated);
    }

    @Transactional
    public void delete(Long internshipId, Long studentId) {
        Internship internship = internshipRepo.findById(internshipId)
                .orElseThrow(() -> new ResourceNotFoundException("Internship not found: " + internshipId));

        if (studentId != null && !internship.getStudent().getId().equals(studentId)) {
            throw new ResourceNotFoundException("Internship not found for student: " + internshipId);
        }

        if (internship.getCertificateStorageKey() != null) {
            cleanupOldCertificateFile(internship.getCertificateStorageKey());
        }

        internshipRepo.delete(internship);
    }

    @Transactional
    public InternshipDto uploadCertificate(Long internshipId, Long studentId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Uploaded certificate file cannot be empty");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BadRequestException("Certificate file exceeds maximum allowed size of 5 MB");
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.contains(".")) {
            throw new BadRequestException("File must have a valid extension (.pdf, .png, .jpg, .jpeg)");
        }

        String extension = originalFilename.substring(originalFilename.lastIndexOf(".")).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BadRequestException("Disallowed file type. Allowed: PDF, PNG, JPG, JPEG");
        }

        String contentType = file.getContentType();
        if (contentType != null && !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase())) {
            throw new BadRequestException("Disallowed MIME type: " + contentType);
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Failed to read uploaded certificate file content");
        }

        if (bytes.length > MAX_FILE_SIZE) {
            throw new BadRequestException("Certificate file exceeds maximum allowed size of 5 MB");
        }

        validateCertificateBytes(bytes, extension);

        Internship internship = internshipRepo.findById(internshipId)
                .orElseThrow(() -> new ResourceNotFoundException("Internship not found: " + internshipId));

        if (studentId != null && !internship.getStudent().getId().equals(studentId)) {
            throw new ResourceNotFoundException("Internship not found for student: " + internshipId);
        }

        // Delete existing certificate file before replacing with new one
        if (internship.getCertificateStorageKey() != null) {
            cleanupOldCertificateFile(internship.getCertificateStorageKey());
        }

        String storageFilename = "cert_" + internshipId + "_" + UUID.randomUUID() + extension;
        Path targetPath = this.uploadDir.resolve(storageFilename).normalize();

        if (!targetPath.startsWith(this.uploadDir)) {
            throw new BadRequestException("Invalid or unsafe file path");
        }

        try {
            Files.write(targetPath, bytes);
        } catch (IOException e) {
            throw new BadRequestException("Failed to store certificate file: " + e.getMessage());
        }

        internship.setCertificateStorageKey(storageFilename);
        Internship updated = internshipRepo.save(internship);
        return toDto(updated);
    }

    @Transactional(readOnly = true)
    public Resource getCertificateResource(Long internshipId, Long studentId) {
        Internship internship = internshipRepo.findById(internshipId)
                .orElseThrow(() -> new ResourceNotFoundException("Internship not found: " + internshipId));

        if (studentId != null && !internship.getStudent().getId().equals(studentId)) {
            throw new ResourceNotFoundException("Internship not found for student: " + internshipId);
        }

        String key = internship.getCertificateStorageKey();
        if (key == null || key.isBlank() || key.contains("..") || key.contains("/") || key.contains("\\")) {
            throw new ResourceNotFoundException("No certificate uploaded for internship: " + internshipId);
        }

        try {
            Path filePath = this.uploadDir.resolve(key).normalize();
            if (!filePath.startsWith(this.uploadDir) || !Files.exists(filePath) || !Files.isRegularFile(filePath)) {
                throw new ResourceNotFoundException("Certificate file could not be found on storage");
            }

            Resource resource = new UrlResource(filePath.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new ResourceNotFoundException("Certificate file is not readable");
            }
        } catch (ResourceNotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new ResourceNotFoundException("Error loading certificate: " + e.getMessage());
        }
    }

    private void cleanupOldCertificateFile(String storageKey) {
        if (storageKey == null || storageKey.isBlank() || storageKey.contains("..") || storageKey.contains("/") || storageKey.contains("\\")) {
            return;
        }
        try {
            Path targetPath = this.uploadDir.resolve(storageKey).normalize();
            if (targetPath.startsWith(this.uploadDir)) {
                Files.deleteIfExists(targetPath);
            }
        } catch (Exception ignored) {
            // Clean-up shouldn't block main workflow if file was already removed externally
        }
    }

    private void validateCertificateBytes(byte[] header, String extension) {
        if (header == null || header.length < 5) {
            throw new BadRequestException("Corrupted or empty certificate file content");
        }

        // 1. Explicitly reject executable / script headers
        if (header.length >= 2 && header[0] == 0x4D && header[1] == 0x5A) { // MZ / EXE
            throw new BadRequestException("Executable files (PE/EXE) are strictly prohibited");
        }
        if (header.length >= 4 && header[0] == 0x7F && header[1] == 0x45 && header[2] == 0x4C && header[3] == 0x46) { // ELF
            throw new BadRequestException("Executable files (ELF) are strictly prohibited");
        }
        if (header.length >= 2 && header[0] == 0x23 && header[1] == 0x21) { // #!
            throw new BadRequestException("Script files are strictly prohibited");
        }
        if (header.length >= 4 && (header[0] == (byte) 0xCA) && (header[1] == (byte) 0xFE) && (header[2] == (byte) 0xBA) && (header[3] == (byte) 0xBE)) {
            throw new BadRequestException("Java bytecode files are strictly prohibited");
        }
        if (header[0] == '<') {
            throw new BadRequestException("HTML/XML/PHP script files are strictly prohibited");
        }

        // 2. Validate magic numbers for allowed formats: PDF (%PDF-), PNG, JPEG
        boolean isPdf = (header.length >= 5 && header[0] == 0x25 && header[1] == 0x50 && header[2] == 0x44 && header[3] == 0x46 && header[4] == 0x2D);
        boolean isJpeg = (header.length >= 3 && header[0] == (byte) 0xFF && header[1] == (byte) 0xD8 && header[2] == (byte) 0xFF);
        boolean isPng = (header.length >= 4 && header[0] == (byte) 0x89 && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47);

        if (!isPdf && !isJpeg && !isPng) {
            throw new BadRequestException("Invalid certificate content. File signature does not match PDF, PNG, or JPEG format");
        }

        // 3. Ensure declared extension matches actual file magic bytes
        if (".pdf".equals(extension) && !isPdf) {
            throw new BadRequestException("File extension is PDF but file content does not match PDF format");
        }
        if ((".jpg".equals(extension) || ".jpeg".equals(extension)) && !isJpeg) {
            throw new BadRequestException("File extension is JPEG but file content does not match JPEG format");
        }
        if (".png".equals(extension) && !isPng) {
            throw new BadRequestException("File extension is PNG but file content does not match PNG format");
        }
    }

    private InternshipDto toDto(Internship i) {
        return new InternshipDto(
                i.getId(),
                i.getInternshipName(),
                i.getInternshipType(),
                i.getCertificateStorageKey()
        );
    }
}
