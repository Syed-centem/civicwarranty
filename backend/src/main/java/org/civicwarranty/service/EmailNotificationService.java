package org.civicwarranty.service;

import org.civicwarranty.config.AppProperties;
import org.civicwarranty.domain.WorkspaceScope;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailNotificationService {

    private final JavaMailSender mailSender;
    private final AppProperties props;

    public EmailNotificationService(JavaMailSender mailSender, AppProperties props) {
        this.mailSender = mailSender;
        this.props = props;
    }

    public void sendScopedNotice(WorkspaceScope scope,
                                 String sandboxTargetEmail,
                                 String productionRecipient,
                                 String subject,
                                 String body) {
        String effectiveRecipient = scope == WorkspaceScope.SANDBOX
                ? (sandboxTargetEmail != null && !sandboxTargetEmail.isBlank()
                ? sandboxTargetEmail
                : props.getMail().getSandboxDefaultEmail())
                : productionRecipient;

        String effectiveSubject = scope == WorkspaceScope.SANDBOX
                ? "[SANDBOX] " + subject
                : subject;

        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(props.getMail().getFrom());
        msg.setTo(effectiveRecipient);
        msg.setSubject(effectiveSubject);
        msg.setText(body);
        mailSender.send(msg);
    }

    public void sendVerificationEmail(String recipientEmail, String fullName, String token) {
        String verifyUrl = props.getFrontendUrl() + "/verify-email?token=" + token;
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(props.getMail().getFrom());
        msg.setTo(recipientEmail);
        msg.setSubject("CivicWarranty — Verify your email address");
        msg.setText("Hello " + fullName + ",\n\n"
                + "Please verify your CivicWarranty account using the token or link below:\n"
                + verifyUrl + "\n\n"
                + "Verification Token: " + token + "\n"
                + "Note: Elevated roles (Contractor, Engineer, Auditor) require Auditor approval before Production access activates.");
        mailSender.send(msg);
    }
}
