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
 * Listener (Konsument) wiadomości dla kanału PUSH.
 */
@Component

public class PushListener {

    // 1. Ręcznie utworzony Logger (zamiast @Slf4j)
    private static final Logger log = LoggerFactory.getLogger(PushListener.class);

    // 2. Repozytorium (zależność)
    private final NotificationRepository repository;

    // 3. Ręczny konstruktor (zamiast @RequiredArgsConstructor)
    public PushListener(NotificationRepository repository) {
        this.repository = repository;
    }

    /**
     * Główna metoda obsługująca kolejkę PUSH_QUEUE.
     */
    @RabbitListener(queues = RabbitConfig.PUSH_QUEUE, containerFactory = "rabbitListenerContainerFactory")
    @Retryable(retryFor = Exception.class, maxAttempts = 3, backoff = @Backoff(delay = 2000))
    public void handlePush(Notification notification) throws Exception {
        log.info(" Próba wysyłki PUSH do: {}", notification.getRecipient());

        // SYMULACJA: Udajemy wysyłkę
        Thread.sleep(5000);

        // Sukces - aktualizacja statusu w bazie
        notification.setStatus(NotificationStatus.SENT);
        repository.save(notification);

        log.info(" PUSH dostarczony do: {}", notification.getRecipient());
    }

    /**
     * Metoda ratunkowa (Recover).
     */
    @Recover
    public void recover(Exception e, Notification notification) {
        log.error(" Ostateczne niepowodzenie wysyłki PUSH do: {}", notification.getRecipient());

        // Oznaczamy jako błąd
        notification.setStatus(NotificationStatus.FAILED);
        repository.save(notification);
    }
}