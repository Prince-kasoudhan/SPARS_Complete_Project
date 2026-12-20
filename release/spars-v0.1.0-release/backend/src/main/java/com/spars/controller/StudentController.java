package com.spars.controller;

import com.spars.dto.StudentCreateRequest;
import com.spars.entity.Student;
import com.spars.security.AccessControlHelper;
import com.spars.security.UserPrincipal;
import com.spars.service.StudentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final StudentService service;
    private final AccessControlHelper accessControlHelper;

    public StudentController(StudentService service, AccessControlHelper accessControlHelper) {
        this.service = service;
        this.accessControlHelper = accessControlHelper;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<Student> list() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public Student get(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
        accessControlHelper.verifyStudentAccess(id, principal);
        return service.findById(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public Student create(@Valid @RequestBody StudentCreateRequest r) {
        return service.create(r);
    }
}
