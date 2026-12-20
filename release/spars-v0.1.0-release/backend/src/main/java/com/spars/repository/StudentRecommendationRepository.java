package com.spars.repository;

import com.spars.entity.RecommendationStatus;
import com.spars.entity.StudentRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StudentRecommendationRepository extends JpaRepository<StudentRecommendation, Long> {
    List<StudentRecommendation> findByStudentIdAndStatusOrderByPriorityAscCreatedAtDesc(Long studentId, RecommendationStatus status);
    List<StudentRecommendation> findByStudentIdOrderByCreatedAtDesc(Long studentId);

    @Query("SELECT sr FROM StudentRecommendation sr LEFT JOIN FETCH sr.careerDomain WHERE sr.student.id = :studentId AND sr.status = :status ORDER BY sr.priority ASC, sr.createdAt DESC")
    List<StudentRecommendation> findActiveByStudentIdWithDomain(@Param("studentId") Long studentId, @Param("status") RecommendationStatus status);

    void deleteByStudentId(Long studentId);

    @Query("SELECT sr.careerDomain.id, sr.careerDomain.domainName, COUNT(DISTINCT sr.student.id) " +
           "FROM StudentRecommendation sr WHERE sr.careerDomain IS NOT NULL " +
           "GROUP BY sr.careerDomain.id, sr.careerDomain.domainName " +
           "ORDER BY COUNT(DISTINCT sr.student.id) DESC")
    List<Object[]> countStudentsPerCareerDomain();
}
