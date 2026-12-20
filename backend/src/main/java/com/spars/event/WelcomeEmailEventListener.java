package com.spars.event;

import com.spars.service.WelcomeEmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class WelcomeEmailEventListener {

    private static final Logger log = LoggerFactory.getLogger(WelcomeEmailEventListener.class);
    private final WelcomeEmailService welcomeEmailService;

    public WelcomeEmailEventListener(WelcomeEmailService welcomeEmailService) {
        this.welcomeEmailService = welcomeEmailService;
    }

    /**
     * Executes strictly AFTER the student registration transaction has successfully committed.
     * With fallbackExecution=false, if the transaction rolled back or no transaction exists,
     * this listener will not execute.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = false)
    public void onStudentRegistered(StudentRegisteredEvent event) {
        log.info("Processing post-commit welcome email dispatch for student ID: {}", event.studentId());
        try {
            welcomeEmailService.sendWelcomeEmailForStudent(event.studentId(), event.fullName(), event.email());
        } catch (Exception ex) {
            log.error("Safe catch: Error handling welcome email event for student ID: {}", event.studentId(), ex);
        }
    }
}
