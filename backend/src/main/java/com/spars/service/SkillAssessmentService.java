package com.spars.service;

import com.spars.dto.*;
import com.spars.entity.*;
import com.spars.exception.ForbiddenException;
import com.spars.exception.ResourceNotFoundException;
import com.spars.exception.UnauthorizedException;
import com.spars.exception.ValidationException;
import com.spars.repository.SkillAssessmentRepository;
import com.spars.repository.SkillRepository;
import com.spars.repository.StudentRepository;
import com.spars.repository.StudentSkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class SkillAssessmentService {

    private final SkillAssessmentRepository assessmentRepo;
    private final SkillRepository skillRepo;
    private final StudentSkillRepository studentSkillRepo;
    private final StudentRepository studentRepo;
    private final AuditLogService auditLogService;
    private final DataQualityService dataQualityService;

    // Built-in question bank for verifiable evidence-based skill testing
    private record QuizItem(String question, List<String> options, int correctIndex, String explanation) {}

    private static final Map<String, List<QuizItem>> QUESTION_BANK = new HashMap<>();

    static {
        QUESTION_BANK.put("Java", List.of(
                new QuizItem(
                        "Which memory area in the JVM is shared among all threads and stores class structures?",
                        List.of("Stack", "Method Area / Metaspace", "Program Counter Register", "Native Method Stack"),
                        1,
                        "Metaspace (Method Area) stores class metadata and static variables shared across threads."
                ),
                new QuizItem(
                        "What is the time complexity of searching an element in a balanced Java TreeMap?",
                        List.of("O(1)", "O(log N)", "O(N)", "O(N log N)"),
                        1,
                        "TreeMap is backed by a Red-Black tree guaranteeing O(log N) operations."
                ),
                new QuizItem(
                        "Which keyword ensures changes to a variable are immediately visible to all other threads in Java?",
                        List.of("transient", "synchronized", "volatile", "final"),
                        2,
                        "volatile establishes a happens-before relationship for read and write visibility."
                ),
                new QuizItem(
                        "What happens when an unchecked exception is thrown and not caught in a Java thread?",
                        List.of("JVM immediately shuts down", "The current thread terminates while other threads continue", "It converts to a checked exception", "The method retries automatically"),
                        1,
                        "Uncaught unchecked exceptions terminate the executing thread unless an UncaughtExceptionHandler handles it."
                ),
                new QuizItem(
                        "In Java Streams, which operation is considered a terminal operation?",
                        List.of("map()", "filter()", "collect()", "peek()"),
                        2,
                        "collect() is a terminal operation that triggers stream evaluation and gathers results."
                )
        ));

        QUESTION_BANK.put("Spring Boot", List.of(
                new QuizItem(
                        "Which annotation marks a configuration class that declares one or more @Bean methods in Spring?",
                        List.of("@Service", "@Configuration", "@Component", "@Repository"),
                        1,
                        "@Configuration indicates that a class can be used by the Spring IoC container as a source of bean definitions."
                ),
                new QuizItem(
                        "What is the default bean scope in Spring Framework?",
                        List.of("Prototype", "Singleton", "Request", "Session"),
                        1,
                        "Spring beans are singleton scoped by default within the ApplicationContext."
                ),
                new QuizItem(
                        "Which HTTP status code is most appropriate for a successful resource creation in a REST API?",
                        List.of("200 OK", "201 Created", "202 Accepted", "204 No Content"),
                        1,
                        "HTTP 201 Created indicates successful creation of a new URI resource."
                ),
                new QuizItem(
                        "How does @Transactional handle unchecked RuntimeExceptions by default?",
                        List.of("It commits the transaction", "It rolls back the transaction", "It ignores the exception", "It retries the query"),
                        1,
                        "Spring declarative transactions automatically roll back on RuntimeException and Error."
                ),
                new QuizItem(
                        "What is the primary role of Spring Data JPA Repositories?",
                        List.of("Compiling SQL to native bytecode", "Providing declarative CRUD abstraction over EntityManager", "Replacing the relational database engine", "Managing HTTP sessions"),
                        1,
                        "Spring Data JPA abstracts boilerplate entity manager queries with repository interfaces."
                )
        ));

        QUESTION_BANK.put("MySQL", List.of(
                new QuizItem(
                        "Which index type is best suited for range queries like BETWEEN or comparison operators (<, >)?",
                        List.of("HASH Index", "B-Tree Index", "FULLTEXT Index", "SPATIAL Index"),
                        1,
                        "B-Tree indexes maintain sorted order, making them ideal for range and prefix searches."
                ),
                new QuizItem(
                        "Which SQL isolation level prevents dirty reads, non-repeatable reads, and phantom reads?",
                        List.of("Read Uncommitted", "Read Committed", "Repeatable Read", "Serializable"),
                        3,
                        "Serializable provides strict transaction isolation preventing all concurrency anomalies."
                ),
                new QuizItem(
                        "What does the EXPLAIN statement in MySQL reveal?",
                        List.of("Disk sector fragmentation", "Query execution plan and index utilization", "Table backup checksum", "User access permissions"),
                        1,
                        "EXPLAIN displays how MySQL optimizer executes queries, joins, and evaluates indexes."
                ),
                new QuizItem(
                        "What is the effect of an ON DELETE CASCADE constraint on a foreign key?",
                        List.of("It blocks deletion of the parent record", "It automatically deletes corresponding child rows when parent is deleted", "It sets child foreign key to NULL", "It rolls back the deletion"),
                        1,
                        "CASCADE propagates parent deletion to all referencing child rows."
                ),
                new QuizItem(
                        "Which clause is used to filter aggregated data resulting from a GROUP BY statement?",
                        List.of("WHERE", "HAVING", "LIMIT", "ORDER BY"),
                        1,
                        "HAVING filters groups of rows after aggregation, whereas WHERE filters individual rows before aggregation."
                )
        ));

        QUESTION_BANK.put("React", List.of(
                new QuizItem(
                        "What is the main purpose of the useEffect hook in React?",
                        List.of("Managing local state", "Performing side effects such as data fetching and DOM subscriptions", "Rendering JSX components", "Replacing the Redux store"),
                        1,
                        "useEffect allows executing side effects synchronized with component lifecycle and state dependencies."
                ),
                new QuizItem(
                        "Why should keys passed to list elements in React be stable and unique?",
                        List.of("To sort items alphabetically", "To help React identify which items have changed, been added, or removed for reconciliation", "To enable CSS selector styling", "To persist elements in localStorage"),
                        1,
                        "Unique keys allow the Virtual DOM reconciliation algorithm to efficiently track list mutations."
                ),
                new QuizItem(
                        "Which hook memoizes an expensive calculation between re-renders?",
                        List.of("useCallback", "useMemo", "useRef", "useReducer"),
                        1,
                        "useMemo caches calculated values until specified dependency values change."
                ),
                new QuizItem(
                        "In React, state updates triggered by useState setters are:",
                        List.of("Synchronous and blocking", "Asynchronous and scheduled/batched", "Permanent across browser refreshes", "Directly mutating the DOM tree"),
                        1,
                        "React batches state updates asynchronously for optimal rendering performance."
                ),
                new QuizItem(
                        "What does React.memo do?",
                        List.of("Stores data in sessionStorage", "Skips re-rendering a component if its props have not changed", "Enables Server-Side Rendering", "Profiles JavaScript memory usage"),
                        1,
                        "React.memo is a higher-order component for memoizing rendered output when props are shallowly equal."
                )
        ));

        QUESTION_BANK.put("DSA", List.of(
                new QuizItem(
                        "What is the worst-case time complexity of QuickSort?",
                        List.of("O(N)", "O(N log N)", "O(N^2)", "O(2^N)"),
                        2,
                        "When pivot selection yields highly unbalanced partitions, QuickSort degrades to O(N^2)."
                ),
                new QuizItem(
                        "Which data structure is most appropriate for implementing Breadth-First Search (BFS)?",
                        List.of("Stack", "Queue", "Max-Heap", "Binary Search Tree"),
                        1,
                        "BFS explores graph levels iteratively using a FIFO Queue."
                ),
                new QuizItem(
                        "What algorithm finds the shortest path between all pairs of vertices in a weighted graph?",
                        List.of("Dijkstra's Algorithm", "Floyd-Warshall Algorithm", "Prim's Algorithm", "Kruskal's Algorithm"),
                        1,
                        "Floyd-Warshall is a dynamic programming algorithm for all-pairs shortest paths in O(V^3)."
                ),
                new QuizItem(
                        "What is the average time complexity of insertion and lookup in a Hash Table?",
                        List.of("O(1)", "O(log N)", "O(N)", "O(N log N)"),
                        0,
                        "Hash tables provide constant average time O(1) assuming a uniform hash distribution."
                ),
                new QuizItem(
                        "Which algorithmic paradigm does the Merge Sort algorithm employ?",
                        List.of("Greedy Approach", "Divide and Conquer", "Backtracking", "Dynamic Programming"),
                        1,
                        "Merge Sort divides the array into halves, sorts recursively, and merges sorted sub-arrays."
                )
        ));
    }

    public SkillAssessmentService(
            SkillAssessmentRepository assessmentRepo,
            SkillRepository skillRepo,
            StudentSkillRepository studentSkillRepo,
            StudentRepository studentRepo,
            AuditLogService auditLogService,
            DataQualityService dataQualityService
    ) {
        this.assessmentRepo = assessmentRepo;
        this.skillRepo = skillRepo;
        this.studentSkillRepo = studentSkillRepo;
        this.studentRepo = studentRepo;
        this.auditLogService = auditLogService;
        this.dataQualityService = dataQualityService;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAvailableQuizzes() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (String skillName : QUESTION_BANK.keySet()) {
            skillRepo.findBySkillNameIgnoreCase(skillName).ifPresent(skill -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("skillId", skill.getId());
                map.put("skillName", skill.getSkillName());
                map.put("categoryName", skill.getCategory().getCategoryName());
                map.put("questionCount", QUESTION_BANK.get(skillName).size());
                map.put("maxScore", 100.0);
                list.add(map);
            });
        }
        return list;
    }

    @Transactional(readOnly = true)
    public List<AssessmentQuestionDto> getQuizQuestions(Long skillId) {
        Skill skill = skillRepo.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found: " + skillId));

        List<QuizItem> items = QUESTION_BANK.get(skill.getSkillName());
        if (items == null || items.isEmpty()) {
            throw new ValidationException("No standardized assessment is currently configured for skill: " + skill.getSkillName());
        }

        List<AssessmentQuestionDto> dtoList = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            QuizItem item = items.get(i);
            dtoList.add(new AssessmentQuestionDto(i, item.question(), item.options()));
        }
        return dtoList;
    }

    @Transactional
    public AssessmentResultDto submitAssessment(Long studentId, AssessmentSubmissionRequest request) {
        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        Skill skill = skillRepo.findById(request.skillId())
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found: " + request.skillId()));

        List<QuizItem> items = QUESTION_BANK.get(skill.getSkillName());
        if (items == null || items.isEmpty()) {
            throw new ValidationException("No assessment questions configured for skill: " + skill.getSkillName());
        }

        int totalQuestions = items.size();
        int correctCount = 0;
        Map<Integer, Integer> answers = request.answers() != null ? request.answers() : Map.of();

        for (int i = 0; i < totalQuestions; i++) {
            Integer studentAnswer = answers.get(i);
            QuizItem item = items.get(i);
            if (studentAnswer != null && studentAnswer == item.correctIndex()) {
                correctCount++;
            }
        }

        double score = (double) correctCount / totalQuestions * 100.0;
        double maxScore = 100.0;
        double percentage = Math.round(score * 10.0) / 10.0;
        boolean passed = percentage >= 60.0;

        SkillLevel verifiedLevel = percentage >= 80.0
                ? SkillLevel.ADVANCED
                : (percentage >= 60.0 ? SkillLevel.INTERMEDIATE : SkillLevel.BEGINNER);

        // 1. Record historical assessment
        SkillAssessment assessment = new SkillAssessment(
                student,
                skill,
                AssessmentType.QUIZ,
                percentage,
                maxScore,
                "v2.0-evidence-based"
        );
        SkillAssessment savedAssessment = assessmentRepo.save(assessment);

        // 2. Update StudentSkill mapping with ASSESSED evidence
        StudentSkill studentSkill = studentSkillRepo.findByStudentIdAndSkillId(studentId, skill.getId())
                .orElseGet(() -> {
                    StudentSkill ss = new StudentSkill();
                    ss.setStudent(student);
                    ss.setSkill(skill);
                    ss.setSelfReportedLevel(SkillLevel.BEGINNER);
                    return ss;
                });

        studentSkill.setAssessmentScore(percentage);
        studentSkill.setAssessmentStatus(AssessmentStatus.ASSESSED);
        if (passed) {
            studentSkill.setSelfReportedLevel(verifiedLevel);
        }
        studentSkill.setUpdatedAt(LocalDateTime.now());
        studentSkillRepo.save(studentSkill);
        dataQualityService.syncProfileCompleteness(studentId);

        String feedback = passed
                ? String.format("Congratulations! You demonstrated verified proficiency in %s with a score of %.1f%% (%s level).", skill.getSkillName(), percentage, verifiedLevel)
                : String.format("Score: %.1f%%. Review key concepts and retake the assessment to demonstrate verified proficiency.", percentage);

        auditLogService.log(
                "SKILL_ASSESSMENT_COMPLETED",
                student.getEmail(),
                "SkillAssessment:" + savedAssessment.getId(),
                "Assessed " + skill.getSkillName() + " with score " + percentage + "%"
        );

        return new AssessmentResultDto(
                savedAssessment.getId(),
                skill.getId(),
                skill.getSkillName(),
                percentage,
                maxScore,
                percentage,
                passed,
                verifiedLevel,
                feedback
        );
    }

    @Transactional(readOnly = true)
    public List<SkillAssessmentDto> getStudentAssessments(Long studentId) {
        return assessmentRepo.findByStudentIdWithSkill(studentId).stream()
                .map(a -> new SkillAssessmentDto(
                        a.getId(),
                        a.getSkill().getId(),
                        a.getSkill().getSkillName(),
                        a.getAssessmentType(),
                        a.getScore(),
                        a.getMaxScore(),
                        Math.round((a.getScore() / a.getMaxScore() * 100.0) * 10.0) / 10.0,
                        a.getAssessedAt(),
                        a.getAssessmentVersion()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public SkillAssessmentDto getAssessmentById(Long assessmentId, Long studentId) {
        SkillAssessment a = assessmentRepo.findById(assessmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment not found: " + assessmentId));

        if (studentId != null && !a.getStudent().getId().equals(studentId)) {
            throw new ForbiddenException("Access denied: You do not have permission to view this assessment");
        }

        return new SkillAssessmentDto(
                a.getId(),
                a.getSkill().getId(),
                a.getSkill().getSkillName(),
                a.getAssessmentType(),
                a.getScore(),
                a.getMaxScore(),
                Math.round((a.getScore() / a.getMaxScore() * 100.0) * 10.0) / 10.0,
                a.getAssessedAt(),
                a.getAssessmentVersion()
        );
    }
}
