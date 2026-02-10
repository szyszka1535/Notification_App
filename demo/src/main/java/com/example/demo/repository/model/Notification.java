package com.example.demo.repository.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String recipient;
    private String message;
    private String channel; // EMAIL, SMS, PUSH
    private String priority; // HIGH, LOW

    private LocalDateTime scheduledTime;

    @Enumerated(EnumType.STRING)
    private NotificationStatus status; // PENDING, SENT, FAILED

    // --- 1. Pusty konstruktor (wymagany przez JPA) ---
    public Notification() {
    }

    // --- 2. Konstruktor ze wszystkimi polami (przydatny zamiast @Builder) ---
    public Notification(String recipient, String message, String channel, String priority, LocalDateTime scheduledTime, NotificationStatus status) {
        this.recipient = recipient;
        this.message = message;
        this.channel = channel;
        this.priority = priority;
        this.scheduledTime = scheduledTime;
        this.status = status;
    }

    // --- 3. Gettery i Settery (zamiast @Data) ---
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRecipient() { return recipient; }
    public void setRecipient(String recipient) { this.recipient = recipient; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }

    public LocalDateTime getScheduledTime() { return scheduledTime; }
    public void setScheduledTime(LocalDateTime scheduledTime) { this.scheduledTime = scheduledTime; }

    public NotificationStatus getStatus() { return status; }
    public void setStatus(NotificationStatus status) { this.status = status; }
}