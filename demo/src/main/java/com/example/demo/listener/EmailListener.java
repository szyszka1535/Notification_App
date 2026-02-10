package com.example.demo.listener;

import com.example.demo.config.RabbitConfig;
import com.example.demo.repository.NotificationRepository;
import com.example.demo.repository.model.Notification;
import com.example.demo.repository.model.NotificationStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

/**
 * Listener (Konsument) wiadomości dla kanału EMAIL.
 */
@Component

public class EmailListener {

    // 1. Ręczna definicja Loggera
    private static final Logger log = LoggerFactory.getLogger(EmailListener.class);

    // 2. Zależność
    private final NotificationRepository repository;

    // 3. Ręczny konstruktor
    public EmailListener(NotificationRepository repository) {
        this.repository = repository;
    }

    /**
     * Główna metoda przetwarzająca wiadomość.
     */
    @RabbitListener(queues = RabbitConfig.EMAIL_QUEUE, containerFactory = "rabbitListenerContainerFactory")
    @Retryable(retryFor = Exception.class, maxAttempts = 3, backoff = @Backoff(delay = 2000))
    public void handleEmail(Notification notification) throws Exception {
        log.info(" Próba wysyłki EMAIL do: {}", notification.getRecipient());

        // SYMULACJA: Udajemy, że łączymy się z serwerem
        Thread.sleep(5000);


        // SUKCES
        notification.setStatus(NotificationStatus.SENT);
        repository.save(notification);

        log.info(" EMAIL wysłany pomyślnie do: {}", notification.getRecipient());
    }

    /**
     * Metoda ratunkowa (Fallback / Recovery).
     */
    @Recover
    public void recover(Exception e, Notification notification) {
        log.error(" Ostateczne niepowodzenie wysyłki EMAIL do: {}. Błąd: {}", notification.getRecipient(), e.getMessage());

        notification.setStatus(NotificationStatus.FAILED);
        repository.save(notification);
    }
}