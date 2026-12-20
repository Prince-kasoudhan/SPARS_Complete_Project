package com.spars.config;

import com.spars.entity.*;
import com.spars.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Component
@Order(10)
public class CatalogBootstrap implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(CatalogBootstrap.class);

    private final SkillCategoryRepository categoryRepo;
    private final SkillRepository skillRepo;
    private final CareerDomainRepository domainRepo;
    private final CareerDomainSkillRepository domainSkillRepo;

    public CatalogBootstrap(
            SkillCategoryRepository categoryRepo,
            SkillRepository skillRepo,
            CareerDomainRepository domainRepo,
            CareerDomainSkillRepository domainSkillRepo
    ) {
        this.categoryRepo = categoryRepo;
        this.skillRepo = skillRepo;
        this.domainRepo = domainRepo;
        this.domainSkillRepo = domainSkillRepo;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (categoryRepo.count() > 0 && domainRepo.count() > 0) {
            return;
        }

        log.info("Bootstrapping master Skill Categories, Skills, and Career Domains...");

        // 1. Categories
        SkillCategory langCat = getOrCreateCategory("Programming Languages", "Core syntax, paradigms, and language fundamentals");
        SkillCategory csCat = getOrCreateCategory("Computer Science Fundamentals", "OS, Networks, DBMS, and core principles");
        SkillCategory dsaCat = getOrCreateCategory("Data Structures and Algorithms", "Algorithms, complexity analysis, and problem-solving");
        SkillCategory backendCat = getOrCreateCategory("Backend Development", "Server-side architectures, REST APIs, and microservices");
        SkillCategory frontendCat = getOrCreateCategory("Frontend Development", "Modern web interfaces, component architectures, and responsive UI");
        SkillCategory dbCat = getOrCreateCategory("Databases", "Relational and non-relational database management and optimization");
        SkillCategory cloudCat = getOrCreateCategory("Cloud/DevOps", "Containers, orchestration, CI/CD, and infrastructure");
        SkillCategory dsCat = getOrCreateCategory("Data Science/AI", "Data analysis, machine learning, and mathematical models");
        SkillCategory testCat = getOrCreateCategory("Testing", "Unit, integration, and automated end-to-end testing");
        SkillCategory profCat = getOrCreateCategory("Professional Skills", "System design, code review, and engineering practices");

        // 2. Skills
        Map<String, Skill> skills = new HashMap<>();
        skills.put("Java", getOrCreateSkill("Java", langCat, "Object-oriented language for enterprise and backend systems"));
        skills.put("Python", getOrCreateSkill("Python", langCat, "Multi-purpose high-level programming language"));
        skills.put("JavaScript", getOrCreateSkill("JavaScript", langCat, "Language of the web, modern ES6+ features"));
        skills.put("TypeScript", getOrCreateSkill("TypeScript", langCat, "Typed superset of JavaScript"));
        skills.put("C++", getOrCreateSkill("C++", langCat, "High-performance systems and competitive programming language"));

        skills.put("DBMS", getOrCreateSkill("DBMS", csCat, "Database management principles and ACID compliance"));
        skills.put("Computer Networks", getOrCreateSkill("Computer Networks", csCat, "OSI model, TCP/IP, DNS, and protocols"));
        skills.put("Operating Systems", getOrCreateSkill("Operating Systems", csCat, "Process scheduling, memory management, and file systems"));

        skills.put("DSA", getOrCreateSkill("DSA", dsaCat, "Data structures, graph theory, trees, dynamic programming"));
        skills.put("Problem Solving", getOrCreateSkill("Problem Solving", dsaCat, "Algorithmic thinking and edge-case handling"));

        skills.put("Spring Boot", getOrCreateSkill("Spring Boot", backendCat, "Enterprise Java framework for production-ready microservices"));
        skills.put("REST APIs", getOrCreateSkill("REST APIs", backendCat, "Contract-first API design, HTTP methods, status codes"));
        skills.put("Node.js", getOrCreateSkill("Node.js", backendCat, "Event-driven asynchronous JavaScript runtime"));

        skills.put("React", getOrCreateSkill("React", frontendCat, "Component-based declarative UI library with hooks"));
        skills.put("HTML5/CSS3", getOrCreateSkill("HTML5/CSS3", frontendCat, "Semantic structure and modern styling standards"));

        skills.put("MySQL", getOrCreateSkill("MySQL", dbCat, "Relational database management with indexing and query tuning"));
        skills.put("PostgreSQL", getOrCreateSkill("PostgreSQL", dbCat, "Advanced open-source relational database"));
        skills.put("Redis", getOrCreateSkill("Redis", dbCat, "In-memory caching and data structures"));

        skills.put("Docker", getOrCreateSkill("Docker", cloudCat, "Containerization and environment portability"));
        skills.put("Git", getOrCreateSkill("Git", cloudCat, "Distributed version control and team branching workflows"));
        skills.put("CI/CD", getOrCreateSkill("CI/CD", cloudCat, "Continuous integration and automated delivery pipelines"));

        skills.put("Machine Learning", getOrCreateSkill("Machine Learning", dsCat, "Supervised and unsupervised statistical learning"));
        skills.put("Pandas", getOrCreateSkill("Pandas", dsCat, "Data manipulation and analysis library"));

        skills.put("JUnit", getOrCreateSkill("JUnit", testCat, "Java testing framework for unit and parameterized tests"));
        skills.put("Mockito", getOrCreateSkill("Mockito", testCat, "Mocking library for test-driven isolation"));

        skills.put("System Design", getOrCreateSkill("System Design", profCat, "Scalable architecture, caching, and load balancing"));

        // 3. Career Domains
        CareerDomain backendDomain = getOrCreateDomain("Backend Development", "Designing robust server-side architectures, APIs, and data access layers.");
        CareerDomain frontendDomain = getOrCreateDomain("Frontend Development", "Creating responsive, accessible, high-performance web interfaces.");
        CareerDomain fullstackDomain = getOrCreateDomain("Full-Stack Development", "End-to-end web engineering covering both client and server tiers.");
        CareerDomain dataAnalyticsDomain = getOrCreateDomain("Data Analytics", "Transforming raw data into actionable insights through statistical analysis.");
        CareerDomain cloudDevopsDomain = getOrCreateDomain("Cloud/DevOps", "Automating deployment pipelines, containerizing services, and cloud operations.");
        CareerDomain qaTestingDomain = getOrCreateDomain("QA/Testing", "Ensuring software quality, reliability, and automated regression protection.");

        // 4. Career Domain Skills Requirements
        seedDomainSkill(backendDomain, skills.get("Spring Boot"), SkillLevel.INTERMEDIATE, 2.0, true);
        seedDomainSkill(backendDomain, skills.get("Java"), SkillLevel.INTERMEDIATE, 2.0, true);
        seedDomainSkill(backendDomain, skills.get("REST APIs"), SkillLevel.INTERMEDIATE, 1.5, true);
        seedDomainSkill(backendDomain, skills.get("MySQL"), SkillLevel.INTERMEDIATE, 1.5, true);
        seedDomainSkill(backendDomain, skills.get("Git"), SkillLevel.BEGINNER, 1.0, false);
        seedDomainSkill(backendDomain, skills.get("Docker"), SkillLevel.BEGINNER, 1.0, false);

        seedDomainSkill(frontendDomain, skills.get("React"), SkillLevel.INTERMEDIATE, 2.0, true);
        seedDomainSkill(frontendDomain, skills.get("JavaScript"), SkillLevel.INTERMEDIATE, 2.0, true);
        seedDomainSkill(frontendDomain, skills.get("HTML5/CSS3"), SkillLevel.INTERMEDIATE, 1.5, true);
        seedDomainSkill(frontendDomain, skills.get("REST APIs"), SkillLevel.BEGINNER, 1.0, false);
        seedDomainSkill(frontendDomain, skills.get("Git"), SkillLevel.BEGINNER, 1.0, false);

        seedDomainSkill(fullstackDomain, skills.get("Java"), SkillLevel.INTERMEDIATE, 1.5, true);
        seedDomainSkill(fullstackDomain, skills.get("Spring Boot"), SkillLevel.INTERMEDIATE, 1.5, true);
        seedDomainSkill(fullstackDomain, skills.get("React"), SkillLevel.INTERMEDIATE, 1.5, true);
        seedDomainSkill(fullstackDomain, skills.get("MySQL"), SkillLevel.INTERMEDIATE, 1.5, true);
        seedDomainSkill(fullstackDomain, skills.get("REST APIs"), SkillLevel.INTERMEDIATE, 1.5, true);
        seedDomainSkill(fullstackDomain, skills.get("Git"), SkillLevel.BEGINNER, 1.0, false);

        seedDomainSkill(dataAnalyticsDomain, skills.get("Python"), SkillLevel.INTERMEDIATE, 2.0, true);
        seedDomainSkill(dataAnalyticsDomain, skills.get("MySQL"), SkillLevel.INTERMEDIATE, 2.0, true);
        seedDomainSkill(dataAnalyticsDomain, skills.get("Pandas"), SkillLevel.INTERMEDIATE, 1.5, true);
        seedDomainSkill(dataAnalyticsDomain, skills.get("Machine Learning"), SkillLevel.BEGINNER, 1.0, false);

        seedDomainSkill(cloudDevopsDomain, skills.get("Docker"), SkillLevel.INTERMEDIATE, 2.0, true);
        seedDomainSkill(cloudDevopsDomain, skills.get("CI/CD"), SkillLevel.INTERMEDIATE, 1.5, true);
        seedDomainSkill(cloudDevopsDomain, skills.get("Git"), SkillLevel.INTERMEDIATE, 1.5, true);
        seedDomainSkill(cloudDevopsDomain, skills.get("Operating Systems"), SkillLevel.INTERMEDIATE, 1.0, true);

        seedDomainSkill(qaTestingDomain, skills.get("Java"), SkillLevel.INTERMEDIATE, 1.5, true);
        seedDomainSkill(qaTestingDomain, skills.get("JUnit"), SkillLevel.INTERMEDIATE, 2.0, true);
        seedDomainSkill(qaTestingDomain, skills.get("Mockito"), SkillLevel.INTERMEDIATE, 1.5, true);
        seedDomainSkill(qaTestingDomain, skills.get("REST APIs"), SkillLevel.BEGINNER, 1.0, false);

        log.info("Catalog Bootstrap finished: Seeded {} categories, {} skills, {} domains.",
                categoryRepo.count(), skillRepo.count(), domainRepo.count());
    }

    private SkillCategory getOrCreateCategory(String name, String desc) {
        return categoryRepo.findByCategoryNameIgnoreCase(name)
                .orElseGet(() -> categoryRepo.save(new SkillCategory(name, desc)));
    }

    private Skill getOrCreateSkill(String name, SkillCategory cat, String desc) {
        return skillRepo.findBySkillNameIgnoreCase(name)
                .orElseGet(() -> skillRepo.save(new Skill(name, cat, desc)));
    }

    private CareerDomain getOrCreateDomain(String name, String desc) {
        return domainRepo.findByDomainNameIgnoreCase(name)
                .orElseGet(() -> domainRepo.save(new CareerDomain(name, desc)));
    }

    private void seedDomainSkill(CareerDomain domain, Skill skill, SkillLevel level, Double weight, Boolean isCore) {
        if (skill == null || domain == null) return;
        boolean exists = domainSkillRepo.findByCareerDomainId(domain.getId()).stream()
                .anyMatch(ds -> ds.getSkill().getId().equals(skill.getId()));
        if (!exists) {
            domainSkillRepo.save(new CareerDomainSkill(domain, skill, level, weight, isCore));
        }
    }
}
