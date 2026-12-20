# SPARS Architecture

```text
React + Vite frontend
        |
        v
Spring Boot REST API (Java)
        |                 |
        v                 v
MySQL database       Python ML service (FastAPI)
```

## Main modules
1. Student profile and registration
2. Academic records
3. Skills and coding profile
4. Projects
5. Internships and certificate metadata
6. Student dashboard
7. Performance analysis and recommendations
8. Admin/authorization (to implement securely)

## Data rules
- Student is the parent record.
- AcademicRecord and SkillProfile are one-to-one with Student.
- Projects and Internships are one-to-many with Student.
- Never include Course or Branch fields.
- Recommendations should be explainable and must not promise outcomes.
