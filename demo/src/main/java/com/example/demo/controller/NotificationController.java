package com.example.demo.controller;

import com.example.demo.repository.model.Notification;
import com.example.demo.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Kontroler REST (Warstwa API).
 * Klasa tłumaczy ruch sieciowy (HTTP GET/POST/DELETE) na wywołania metod w Javie (Service).
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    // Wstrzykiwanie zależności przez konstruktor (rekomendowane w Springu)
    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /**
     * Endpoint: POST /api/notifications
     */
    @PostMapping
    public ResponseEntity<String> createNotification(@RequestBody Notification notification) {
        // Przekazujemy logikę do serwisu.
        // Kontroler nie powinien podejmować decyzji biznesowych (np. o ciszy nocnej),
        // jest tylko "recepcjonistą".
        notificationService.createNotification(notification);

        return ResponseEntity.ok("Powiadomienie zostało przyjęte do realizacji.");
    }


    /**
     * Endpoint: DELETE /api/notifications/{id}
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<String> cancelNotification(@PathVariable Long id) {
        notificationService.cancelNotification(id);
        return ResponseEntity.ok("Powiadomienie zostało anulowane.");
    }

    /**
     * Endpoint: POST /api/notifications/{id}/force
     */
    @PostMapping("/{id}/force")
    public ResponseEntity<String> forceSend(@PathVariable Long id) {
        notificationService.forceSendNow(id);
        return ResponseEntity.ok("Wymuszono natychmiastową wysyłkę.");
    }
}