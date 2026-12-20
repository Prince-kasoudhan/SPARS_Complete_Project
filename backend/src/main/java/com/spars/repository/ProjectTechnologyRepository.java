package com.spars.repository;

import com.spars.entity.ProjectTechnology;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProjectTechnologyRepository extends JpaRepository<ProjectTechnology, Long> {
    List<ProjectTechnology> findByProjectId(Long projectId);
    void deleteByProjectId(Long projectId);
}
