package com.example.demo.controller.dto;

import com.example.demo.repository.model.ChannelType;
import com.example.demo.repository.model.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * DTO (Data Transfer Object) - "Opakowanie" na dane wejściowe.
 * <p>
 * Ta klasa służy tylko do jednego celu: odebrania JSON-a z Postmana
 * i zmapowania go na obiekt Javy.
 * <p>
 * Używamy 'record' (dostępne od Javy 14+), co automatycznie daje nam:
 * - niemutowalność (pola final),
 * - konstruktor,
 * - metody gettery (np. recipient()),
 * - metody toString(), equals(), hashCode().
 */
public record CreateNotificationRequest(

        // @NotBlank - Spring sprawdzi, czy pole nie jest nullem ani pustym stringiem ""
        @NotBlank(message = "Odbiorca jest wymagany")
        String recipient, // Np. email "jan@kowalski.pl" albo numer telefonu

        @NotBlank(message = "Treść powiadomienia jest wymagana")
        String content,

        // To pole steruje ROUTINGIEM w RabbitMQ.
        // Jeśli EMAIL -> idzie do emailQueue.
        // Jeśli PUSH -> idzie do pushQueue.
        @NotNull(message = "Kanał wysyłki (EMAIL/PUSH) jest wymagany")
        ChannelType channel,

        // To pole steruje KOLEJNOŚCIĄ w RabbitMQ.
        // Dzięki 'x-max-priority' w konfiguracji, wiadomości HIGH
        // przeskoczą wiadomości LOW w kolejce.
        @NotNull(message = "Priorytet (LOW/HIGH) jest wymagany")
        Priority priority,

        // Logika warunkowa:
        // - Jeśli NULL: Wysyłamy natychmiast (prosto do RabbitMQ).
        // - Jeśli USTAWIONE: Zapisujemy w bazie i Quartz Scheduler wyśle to później.
        LocalDateTime scheduledTime,

        // Potrzebne, żeby Quartz wiedział, czy 12:00 to południe w Warszawie czy w Nowym Jorku.
        String timezone
) {}