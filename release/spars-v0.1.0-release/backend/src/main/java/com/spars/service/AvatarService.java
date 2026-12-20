package com.spars.service;

import com.spars.entity.Student;
import com.spars.exception.BadRequestException;
import com.spars.exception.ResourceNotFoundException;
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
import java.util.Set;
import java.util.UUID;

@Service
public class AvatarService {

    private final StudentRepository studentRepo;
    private final Path avatarDir;

    public static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10 MB
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".webp");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/webp"
    );

    public AvatarService(
            StudentRepository studentRepo,
            @Value("${spars.avatar.dir:./uploads/avatars}") String avatarPath
    ) {
        this.studentRepo = studentRepo;
        this.avatarDir = Paths.get(avatarPath).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.avatarDir);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to initialize avatar storage directory: " + this.avatarDir, e);
        }
    }

    @Transactional
    public Student uploadAvatar(Long studentId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Uploaded avatar image cannot be empty");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BadRequestException("Avatar file exceeds maximum allowed size of 10 MB");
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.contains(".")) {
            throw new BadRequestException("File must have a valid extension (.jpg, .jpeg, .png, .webp)");
        }

        String extension = originalFilename.substring(originalFilename.lastIndexOf(".")).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BadRequestException("Disallowed file extension. Allowed formats: JPEG, PNG, WebP");
        }

        String contentType = file.getContentType();
        if (contentType != null && !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase())) {
            throw new BadRequestException("Disallowed MIME type: " + contentType);
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Failed to read uploaded avatar file content");
        }

        if (bytes.length > MAX_FILE_SIZE) {
            throw new BadRequestException("Avatar file exceeds maximum allowed size of 10 MB");
        }

        validateImageBytes(bytes, extension);

        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        // Clean up previously stored local avatar if any
        cleanupExistingAvatarFile(student.getAvatarUrl());

        String storageFilename = "avatar_" + studentId + "_" + UUID.randomUUID() + extension;
        Path targetPath = this.avatarDir.resolve(storageFilename).normalize();

        if (!targetPath.startsWith(this.avatarDir)) {
            throw new BadRequestException("Invalid or unsafe file path");
        }

        try {
            Files.write(targetPath, bytes);
        } catch (IOException e) {
            throw new BadRequestException("Failed to store avatar image: " + e.getMessage());
        }

        String safeUrlReference = "/api/students/avatar/" + storageFilename;
        student.setAvatarUrl(safeUrlReference);
        return studentRepo.save(student);
    }

    @Transactional
    public Student deleteAvatar(Long studentId) {
        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        cleanupExistingAvatarFile(student.getAvatarUrl());
        student.setAvatarUrl(null);
        return studentRepo.save(student);
    }

    public Resource getAvatarResource(String filename) {
        if (filename == null || filename.isBlank() || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            throw new ResourceNotFoundException("Avatar file not found");
        }

        try {
            Path filePath = this.avatarDir.resolve(filename).normalize();
            if (!filePath.startsWith(this.avatarDir) || !Files.exists(filePath) || !Files.isRegularFile(filePath)) {
                throw new ResourceNotFoundException("Avatar file not found: " + filename);
            }

            Resource resource = new UrlResource(filePath.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new ResourceNotFoundException("Avatar file is not readable: " + filename);
            }
        } catch (ResourceNotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new ResourceNotFoundException("Error loading avatar file: " + e.getMessage());
        }
    }

    public Resource getStudentAvatarResource(Long studentId) {
        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        String avatarUrl = student.getAvatarUrl();
        if (avatarUrl == null || avatarUrl.isBlank()) {
            throw new ResourceNotFoundException("No avatar configured for student: " + studentId);
        }

        if (avatarUrl.startsWith("/api/students/avatar/")) {
            String filename = avatarUrl.substring(avatarUrl.lastIndexOf('/') + 1);
            return getAvatarResource(filename);
        }

        throw new ResourceNotFoundException("Avatar is hosted externally: " + avatarUrl);
    }

    private void cleanupExistingAvatarFile(String avatarUrl) {
        if (avatarUrl == null || !avatarUrl.startsWith("/api/students/avatar/")) {
            return;
        }

        try {
            String filename = avatarUrl.substring(avatarUrl.lastIndexOf('/') + 1);
            if (!filename.contains("..") && !filename.contains("/") && !filename.contains("\\")) {
                Path filePath = this.avatarDir.resolve(filename).normalize();
                if (filePath.startsWith(this.avatarDir)) {
                    Files.deleteIfExists(filePath);
                }
            }
        } catch (Exception ignored) {
            // Clean-up shouldn't break subsequent operations if file was deleted externally
        }
    }

    private void validateImageBytes(byte[] header, String extension) {
        if (header == null || header.length < 12) {
            throw new BadRequestException("Corrupted or empty image file content");
        }

        // 1. Explicitly reject executable / script headers
        if (header[0] == 0x4D && header[1] == 0x5A) { // MZ
            throw new BadRequestException("Executable files (PE/EXE) are strictly prohibited");
        }
        if (header[0] == 0x7F && header[1] == 0x45 && header[2] == 0x4C && header[3] == 0x46) { // ELF
            throw new BadRequestException("Executable files (ELF) are strictly prohibited");
        }
        if (header[0] == 0x23 && header[1] == 0x21) { // #!
            throw new BadRequestException("Script files are strictly prohibited");
        }
        if ((header[0] == (byte) 0xCA) && (header[1] == (byte) 0xFE) && (header[2] == (byte) 0xBA) && (header[3] == (byte) 0xBE)) {
            throw new BadRequestException("Java bytecode files are strictly prohibited");
        }
        if (header[0] == '<') {
            throw new BadRequestException("HTML/XML/PHP script files are strictly prohibited");
        }

        // 2. Validate magic numbers for allowed image formats
        boolean isJpeg = (header[0] == (byte) 0xFF && header[1] == (byte) 0xD8 && header[2] == (byte) 0xFF);
        boolean isPng = (header[0] == (byte) 0x89 && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47);
        boolean isWebp = (header[0] == 0x52 && header[1] == 0x49 && header[2] == 0x46 && header[3] == 0x46 &&
                header[8] == 0x57 && header[9] == 0x45 && header[10] == 0x42 && header[11] == 0x50);

        if (!isJpeg && !isPng && !isWebp) {
            throw new BadRequestException("Invalid image content. File signature does not match JPEG, PNG, or WebP");
        }

        // 3. Ensure declared extension matches actual image magic bytes
        if ((".jpg".equals(extension) || ".jpeg".equals(extension)) && !isJpeg) {
            throw new BadRequestException("File extension is JPEG but file content does not match JPEG format");
        }
        if (".png".equals(extension) && !isPng) {
            throw new BadRequestException("File extension is PNG but file content does not match PNG format");
        }
        if (".webp".equals(extension) && !isWebp) {
            throw new BadRequestException("File extension is WebP but file content does not match WebP format");
        }
    }
}
