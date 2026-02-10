package com.example.demo.service;

import com.example.demo.config.RabbitConfig;
import com.example.demo.repository.NotificationRepository;
import com.example.demo.repository.model.Notification;
import com.example.demo.repository.model.NotificationStatus;
import com.example.demo.scheduler.SendNotificationJob;
import org.quartz.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

/**
 * Serwis zajmujący się wysyłką powiadomień.
 * Pełni rolę "dyspozytorni", która decyduje, czy wiadomość ma zostać wysłana natychmiast,
 * czy zaplanowana na później (np. z powodu daty w przyszłości lub ciszy nocnej).
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    // Stałe definiujące zakres godzin ciszy nocnej (22:00 - 06:00)
    private static final int QUIET_START_HOUR = 22;
    private static final int QUIET_END_HOUR = 6;

    private final NotificationRepository notificationRepository;
    private final RabbitTemplate rabbitTemplate;
    private final Scheduler scheduler; // Komponent Quartz do zarządzania harmonogramem

    public NotificationService(NotificationRepository notificationRepository,
                               RabbitTemplate rabbitTemplate,
                               Scheduler scheduler) {
        this.notificationRepository = notificationRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.scheduler = scheduler;
    }

    /**
     * Główna metoda. Przyjmuje nowe powiadomienie i przetwarza je przez pełny cykl:
     * 1. Ustawienie domyślnego czasu.
     * 2. Walidacja ciszy nocnej (ewentualne przesunięcie czasu).
     * 3. Zapis w bazie danych.
     * 4. Decyzja routingowa (RabbitMQ vs Quartz).
     *
     * @param notification Obiekt powiadomienia otrzymany z kontrolera.
     */
    public void createNotification(Notification notification) {
        log.info("Otrzymano powiadomienie dla: {}", notification.getRecipient());

        // 1. Jeśli użytkownik nie podał daty, przyjmujemy "teraz".
        if (notification.getScheduledTime() == null) {
            notification.setScheduledTime(LocalDateTime.now());
        }

        // 2. Zastosowanie reguł ciszy nocnej.
        // Ta metoda może zmienić 'scheduledTime' w obiekcie notification.
        applyQuietHours(notification);

        // 3. Ustawienie statusu początkowego i zapis do PostgreSQL.
        notification.setStatus(NotificationStatus.PENDING);
        Notification savedNotification = notificationRepository.save(notification);
        log.info("Zapisano w bazie z ID: {}", savedNotification.getId());

        // 4. Logika decyzyjna:
        // Jeśli czas wysyłki jest "teraz" (z marginesem 10s na przetworzenie) -> Wysyłamy do kolejki.
        // Jeśli czas jest w przyszłości (bo użytkownik tak chciał LUB zadziałała cisza nocna) -> Planujemy Joba.
        if (savedNotification.getScheduledTime().isBefore(LocalDateTime.now().plusSeconds(10))) {
            sendToRabbit(savedNotification);
        } else {
            log.info("Powiadomienie zaplanowane na przyszłość: {}", savedNotification.getScheduledTime());
            scheduleQuartzJob(savedNotification);
        }
    }

    /**
     * Logika Ciszy Nocnej.
     * Sprawdza godzinę planowanej wysyłki. Jeśli wypada w zakazanym oknie (22:00-06:00),
     * przesuwa czas na najbliższą godzinę 06:00 rano.
     */
    private void applyQuietHours(Notification notification) {
        LocalDateTime scheduledTime = notification.getScheduledTime();
        int hour = scheduledTime.getHour();

        // Scenariusz A: Jest późny wieczór (np. 23:00). Przesuwamy na 06:00 jutro.
        if (hour >= QUIET_START_HOUR) {
            LocalDateTime nextMorning = scheduledTime
                    .plusDays(1)
                    .withHour(QUIET_END_HOUR)
                    .withMinute(0)
                    .withSecond(0);
            notification.setScheduledTime(nextMorning);
            log.info(" Cisza nocna (po 22:00)! Przesunięto wysyłkę na jutro rano: {}", nextMorning);
        }
        // Scenariusz B: Jest bardzo wcześnie rano (np. 03:00). Przesuwamy na 06:00 dzisiaj.
        else if (hour < QUIET_END_HOUR) {
            LocalDateTime thisMorning = scheduledTime
                    .withHour(QUIET_END_HOUR)
                    .withMinute(0)
                    .withSecond(0);
            notification.setScheduledTime(thisMorning);
            log.info(" Cisza nocna (przed 06:00)! Przesunięto wysyłkę na rano: {}", thisMorning);
        }
    }

    /**
     * Tworzy i rejestruje zadanie (Job) w harmonogramie Quartz.
     * Używane, gdy wiadomość ma zostać wysłana w przyszłości.
     */
    private void scheduleQuartzJob(Notification notification) {
        try {
            // Definicja co ma się wykonać (klasa SendNotificationJob)
            JobDetail jobDetail = JobBuilder.newJob(SendNotificationJob.class)
                    .withIdentity(notification.getId().toString()) // Klucz Joba = ID powiadomienia
                    .usingJobData("notificationId", notification.getId().toString())
                    .build();

            // Konwersja LocalDateTime -> Date (wymagane przez API Quartz)
            Date triggerTime = Date.from(notification.getScheduledTime()
                    .atZone(ZoneId.systemDefault())
                    .toInstant());

            // Definicja kiedy ma się wykonać
            Trigger trigger = TriggerBuilder.newTrigger()
                    .withIdentity(notification.getId().toString())
                    .startAt(triggerTime)
                    .build();

            scheduler.scheduleJob(jobDetail, trigger);
            log.info(" Zaplanowano Joba w Quartzu na godzinę: {}", triggerTime);

        } catch (SchedulerException e) {
            log.error("Błąd podczas planowania zadania w Quartz", e);
            notification.setStatus(NotificationStatus.FAILED);
            notificationRepository.save(notification);
        }
    }

    /**
     * Bezpośrednia wysyłka do wiadomości RabbitMQ.
     * Ustawia odpowiednie nagłówki priorytetów (AMQP Priority).
     */
    private void sendToRabbit(Notification notification) {
        String routingKey = notification.getChannel().toUpperCase(); // np. "EMAIL" lub "PUSH"

        // Używamy MessagePostProcessor, aby zmodyfikować nagłówki wiadomości przed wysłaniem.
        // Jest to niezbędne, aby RabbitMQ obsłużył priorytetyzację (x-max-priority).
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, routingKey, notification, new MessagePostProcessor() {
            @Override
            public Message postProcessMessage(Message message) throws AmqpException {
                String prioString = notification.getPriority() != null ? notification.getPriority() : "LOW";

                // Mapowanie: HIGH -> 10, inne -> 1
                boolean isHigh = "HIGH".equalsIgnoreCase(prioString.trim());
                int priority = isHigh ? 10 : 1;

                message.getMessageProperties().setPriority(priority);

                log.info(" [SERVICE DEBUG] ID: {} | Priorytet: {} | Nagłówek: {}",
                        notification.getId(), prioString, priority);
                return message;
            }
        });

        // Aktualizacja statusu na SENT (Wysłano do kolejki)
        notification.setStatus(NotificationStatus.SENT);
        notificationRepository.save(notification);
        log.info("Wysłano do RabbitMQ [routingKey: {}]", routingKey);
    }

    /**
     * Anuluje zaplanowane powiadomienie.
     * Usuwa Joba z Quartza i aktualizuje status w bazie.
     */
    public void cancelNotification(Long id) {
        try {
            // Usuwamy zadanie z harmonogramu używając klucza (ID powiadomienia)
            scheduler.deleteJob(JobKey.jobKey(id.toString()));

            Notification notification = notificationRepository.findById(id).orElseThrow();
            notification.setStatus(NotificationStatus.CANCELLED);
            notificationRepository.save(notification);

            log.info(" Anulowano powiadomienie ID: {}", id);
        } catch (SchedulerException e) {
            log.error("Błąd Quartz przy anulowaniu", e);
        }
    }

    /**
     * Wymusza natychmiastową wysyłkę zaplanowanego powiadomienia.
     * Usuwa Joba z Quartza (żeby nie wysłał się drugi raz) i wysyła ręcznie do RabbitMQ.
     */
    public void forceSendNow(Long id) {
        try {
            // Najpierw czyścimy harmonogram
            scheduler.deleteJob(JobKey.jobKey(id.toString()));

            // Pobieramy dane i wysyłamy natychmiast
            Notification notification = notificationRepository.findById(id).orElseThrow();
            sendToRabbit(notification);

            log.info(" Wymuszono natychmiastową wysyłkę ID: {}", id);
        } catch (SchedulerException e) {
            log.error("Błąd Quartz przy wymuszaniu", e);
        }
    }
}