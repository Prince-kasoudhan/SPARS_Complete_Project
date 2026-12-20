package com.spars.security;

import com.spars.entity.UserRole;
import com.spars.exception.ForbiddenException;
import com.spars.exception.UnauthorizedException;
import org.springframework.stereotype.Component;

@Component
public class AccessControlHelper {

    public void verifyStudentAccess(Long targetStudentId, UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("User is not authenticated");
        }
        if (principal.getRole() == UserRole.ADMIN) {
            return;
        }
        if (targetStudentId == null || !targetStudentId.equals(principal.getId())) {
            throw new ForbiddenException("Access denied: You do not have permission to access or modify another student's data");
        }
    }

    public Long getEnforceStudentId(UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("User is not authenticated");
        }
        return (principal.getRole() == UserRole.ADMIN) ? null : principal.getId();
    }
}
