package com.example.jobautomation.job;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class JobEmailService {

    private final JavaMailSender mailSender;
    private final String username;
    private final String password;
    private final String recipient;
    private final boolean enabled;

    public JobEmailService(
            JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String username,
            @Value("${spring.mail.password:}") String password,
            @Value("${job-mail.recipient}") String recipient,
            @Value("${job-mail.enabled:false}") boolean enabled
    ) {
        this.mailSender = mailSender;
        this.username = username;
        this.password = password;
        this.recipient = recipient;
        this.enabled = enabled;
    }

    public boolean isConfigured() {
        return enabled
                && !username.isBlank()
                && !password.isBlank()
                && !recipient.isBlank();
    }

    public void send(List<JobMatch> jobs) {
        if (!isConfigured()) {
            throw new IllegalStateException("Configure Gmail SMTP and enable JOB_MAIL_ENABLED before sending");
        }
        if (jobs.isEmpty()) {
            throw new IllegalArgumentException("Refusing to send an empty job email");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(username);
        message.setTo(recipient);
        message.setSubject("New profile-matched jobs (" + jobs.size() + ")");
        message.setText(formatJobs(jobs));
        mailSender.send(message);
    }

    private String formatJobs(List<JobMatch> jobs) {
        StringBuilder body = new StringBuilder("New job listings matching your backend/GenAI profile:\n\n");
        for (JobMatch job : jobs) {
            body.append(job.title()).append('\n')
                    .append("Company: ").append(job.company()).append('\n')
                    .append("Source: ").append(job.source()).append('\n')
                    .append("Location: ").append(job.location()).append('\n')
                    .append("Posted: ").append(job.postedAt().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)).append('\n')
                    .append("Experience: ").append(job.experienceRange() == null ? "Not specified" : job.experienceRange()).append('\n')
                    .append(job.url()).append("\n\n");
        }
        return body.toString();
    }
}
