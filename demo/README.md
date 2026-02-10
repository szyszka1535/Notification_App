# Notification App

Aplikacja backendowa do asynchronicznej wysyłki powiadomień, integrująca Spring Boot, RabbitMQ oraz harmonogram zadań Quartz. Projekt demonstruje obsługę kolejkowania wiadomości oraz automatyzację zadań w architekturze kontenerowej.

## Jak uruchomić

1. **Infrastruktura:** Uruchom bazę danych i brokera komunikatów jednym poleceniem:
   ```bash
   docker-compose up -d
   
2. Uruchomienie projektu poleceniem:
    ```bash
    mvn spring-boot:run