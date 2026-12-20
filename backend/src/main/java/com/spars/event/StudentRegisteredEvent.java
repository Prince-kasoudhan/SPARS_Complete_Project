package com.spars.event;

public record StudentRegisteredEvent(Long studentId, String fullName, String email) {
}
