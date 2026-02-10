package com.example.demo.service;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Klasa narzędziowa (Utility) do operacji na strefach czasowych.
 * Służy do sprawdzania "Ciszy Nocnej".
 */
public class TimezoneUtils {

    // Definicja godzin granicznych ciszy nocnej.
    // final static - bo te wartości są stałe dla całej aplikacji.
    private static final LocalTime QUIET_START = LocalTime.of(22, 0); // 22:00
    private static final LocalTime QUIET_END = LocalTime.of(6, 0);    // 06:00

    /**
     * Sprawdza, czy w danej strefie czasowej panuje teraz noc.
     */
    public static boolean isNightTime(String timezone) {
        try {
            // 1. Zamiana Stringa na obiekt strefy (np. "Europe/Warsaw" -> ZoneId)
            ZoneId zone = ZoneId.of(timezone);

            // 2. Pobranie AKTUALNEJ godziny w TAMTEJ strefie.
            // To jest kluczowe! ZonedDateTime.now(zone) przelicza czas serwera na czas klienta.
            LocalTime now = ZonedDateTime.now(zone).toLocalTime();

            // 3. Sprawdzenie warunku nocy.
            // Używamy OR (||), ponieważ noc "zawija się" przez północ.
            // Jest noc, jeśli godzina jest > 22:00 (np. 23:30)
            // LUB
            // Jest noc, jeśli godzina jest < 06:00 (np. 01:15).
            return now.isAfter(QUIET_START) || now.isBefore(QUIET_END);

        } catch (Exception e) {
            // Fail-safe (Bezpiecznik):
            // Jeśli użytkownik poda błędną strefę (np. "Mars/Crater"), to kod rzuci wyjątek.
            // W takiej sytuacji bezpieczniej jest założyć, że jest DZIEŃ (return false)
            // i wysłać powiadomienie, niż zgubić je całkowicie.
            return false;
        }
    }
}