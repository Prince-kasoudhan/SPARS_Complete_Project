package com.spars.repository;

import com.spars.entity.StudentProject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentProjectRepository extends JpaRepository<StudentProject, Long> {
    List<StudentProject> findByStudentId(Long studentId);
    Optional<StudentProject> findByIdAndStudentId(Long id, Long studentId);
}
