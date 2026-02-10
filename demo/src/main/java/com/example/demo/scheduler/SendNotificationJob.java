package com.example.demo.scheduler;

import com.example.demo.config.RabbitConfig;
import com.example.demo.repository.NotificationRepository;
import com.example.demo.repository.model.Notification;
import com.example.demo.repository.model.NotificationStatus;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Zadanie (Job) wykonywane przez Quartz Scheduler.
 * Uruchamia się automatycznie o zaplanowanej godzinie.
 */
@Component
public class SendNotificationJob implements Job {

    private static final Logger log = LoggerFactory.getLogger(SendNotificationJob.class);

    @Autowired
    private NotificationRepository repository;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    /**
     * Główna metoda wykonywana w momencie "wybicia godziny zero".
     */
    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        // 1. Pobieramy ID powiadomienia z mapy danych (włożyliśmy je tam w NotificationService)
        String idString = context.getJobDetail().getJobDataMap().getString("notificationId");

        if (idString == null) {
            log.warn("Job uruchomiony bez ID powiadomienia! Coś poszło nie tak przy planowaniu.");
            return;
        }

        Long notificationId = Long.valueOf(idString);

        // 2. Pobieramy świeże dane z bazy.
        Notification notification = repository.findById(notificationId).orElse(null);
        if (notification == null) {
            log.warn("Nie znaleziono powiadomienia w bazie o ID: {}", notificationId);
            return;
        }

        String routingKey = notification.getChannel().toUpperCase(); // np. "EMAIL" lub "PUSH"

        // 3. Wysyłka do RabbitMQ.
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, routingKey, notification, new MessagePostProcessor() {
            @Override
            public Message postProcessMessage(Message message) throws AmqpException {

                // A. Pobieramy priorytet z obiektu (zabezpieczenie przed null)
                String prioString = notification.getPriority() != null ? notification.getPriority() : "LOW";

                // B. Logika mapowania: "HIGH" -> 10, inne -> 1
                boolean isHigh = "HIGH".equalsIgnoreCase(prioString.trim());
                int priority = isHigh ? 10 : 1;

                // C. Fizyczne ustawienie nagłówka w protokole AMQP
                message.getMessageProperties().setPriority(priority);

                // D. Log debugujący - potwierdzenie, że kod się wykonał
                log.info(" [JOB DEBUG] ID: {} | Czy HIGH? {} | Ustawiono priorytet: {}",
                        notification.getId(), isHigh, priority);

                return message;
            }
        });

        // 4. Aktualizacja statusu w bazie na SENT
        notification.setStatus(NotificationStatus.SENT);
        repository.save(notification);

        log.info(" Quartz: Zadanie wykonane pomyślnie. Przekazano powiadomienie ID: {} do kolejki: {}", notificationId, routingKey);
    }
}