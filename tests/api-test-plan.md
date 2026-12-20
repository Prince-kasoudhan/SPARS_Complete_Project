# API Test Plan

- [x] Create student with valid name/email returns 201
- [x] Invalid email returns 400
- [x] Missing required name returns 400
- [x] Duplicate email returns 400 or documented conflict response (409 Conflict)
- [x] Unknown student ID returns a documented 404 response
- [x] Course/Branch fields are absent from accepted schemas and persisted data
- [x] Academic values outside expected bounds are rejected
- [x] Academic records capture college email, attendance percentage (0-100%), and validated SGPA/CGPA
- [x] Lateral entry pathway enables optional Class 12 credentials with mandatory Polytechnic Diploma branch selection
- [x] Attendance rates below 75% trigger actionable examination debarment warnings via ML analysis
- [x] User cannot read or modify another student's private records after auth is implemented
- [x] Upload rejects disallowed file types and oversized files
- [x] Dashboard uses persisted profile data, not hardcoded sample values
