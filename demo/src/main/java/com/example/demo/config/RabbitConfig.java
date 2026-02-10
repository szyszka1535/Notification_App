package com.example.demo.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Główna klasa konfiguracyjna infrastruktury RabbitMQ.
 * Definiuje:
 * 1. Topologię (Kolejki, Exchange, Bindingi).
 * 2. Format danych (JSON z obsługą dat).
 * 3. Sposób odbierania wiadomości (Prefetch count).
 */
@Configuration
public class RabbitConfig {

    // Stałe nazwy
    public static final String EMAIL_QUEUE = "email-queue";
    public static final String PUSH_QUEUE = "push-queue";
    public static final String EXCHANGE = "internal.exchange";

    // --- 1. Konfiguracja Kolejek i Exchange ---

    /**
     * Tworzy kolejkę dla E-maili.
     */
    @Bean
    public Queue emailQueue() {
        return QueueBuilder.durable(EMAIL_QUEUE)
                .withArgument("x-max-priority", 10)
                .build();
    }

    /**
     * Tworzy kolejkę dla powiadomień PUSH.
     * Konfiguracja identyczna jak dla E-maili (też obsługuje priorytety).
     */
    @Bean
    public Queue pushQueue() {
        return QueueBuilder.durable(PUSH_QUEUE)
                .withArgument("x-max-priority", 10)
                .build();
    }

    /**
     * Exchange typu DIRECT.
     *  kieruje wiadomość do konkretnej kolejki
     * na podstawie dokładnego dopasowania klucza (Routing Key).
     */
    @Bean
    public DirectExchange exchange() {
        return new DirectExchange(EXCHANGE);
    }

    /**
     * Powiązanie (Binding): Klucz "EMAIL" -> emailQueue.
     */
    @Bean
    public Binding bindingEmail(Queue emailQueue, DirectExchange exchange) {
        return BindingBuilder.bind(emailQueue).to(exchange).with("EMAIL");
    }

    /**
     * Powiązanie (Binding): Klucz "PUSH" -> pushQueue.
     */
    @Bean
    public Binding bindingPush(Queue pushQueue, DirectExchange exchange) {
        return BindingBuilder.bind(pushQueue).to(exchange).with("PUSH");
    }

    // --- 2. Konwerter JSON ---

    /**
     * Konfiguruje serializację wiadomości do formatu JSON.
     * Domyślnie Rabbit wysyła surowe bajty.
     *  Rejestrujemy 'JavaTimeModule', aby poprawnie obsługiwać typ LocalDateTime.
     */
    @Bean
    public MessageConverter jsonMessageConverter() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule()); // Obsługa dat Java 8+
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS); // Format ISO-8601 zamiast liczb
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    // --- 3. RabbitTemplate ---

    /**
     * Narzędzie do wysyłania wiadomości (używane w Service i Jobie).
     */
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        return template;
    }

    // --- 4. Metoda Listenerów (Klucz do priorytetów) ---

    /**
     * Niestandardowa konfiguracja kontenera nasłuchującego (Listenera).
     */
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter());

        // Pobieraj tylko 1 wiadomość naraz.
        factory.setPrefetchCount(1);

        return factory;
    }
}