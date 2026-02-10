package com.example.demo.config;

import org.quartz.spi.TriggerFiredBundle;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.autoconfigure.quartz.SchedulerFactoryBeanCustomizer;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.quartz.SpringBeanJobFactory;

/**
 * Klasa konfiguracyjna integrująca Quartz Scheduler ze Spring Bootem.
 */
@Configuration
public class QuartzConfig {

    /**
     * Tworzy naszą niestandardową metodę Jobów.
     * Przekazujemy jej kontekst aplikacji, aby miała dostęp do wszystkich beanów (serwisów, repozytoriów).
     */
    @Bean
    public SpringBeanJobFactory springBeanJobFactory(ApplicationContext applicationContext) {
        AutoWiringSpringBeanJobFactory jobFactory = new AutoWiringSpringBeanJobFactory();
        jobFactory.setApplicationContext(applicationContext);
        return jobFactory;
    }

    /**
     * Konfiguruje głównego Schedulera , aby używał naszej metody.
     * Dzięki temu każdy Job stworzony przez Quartz przejdzie przez nasze ręce.
     */
    @Bean
    public SchedulerFactoryBeanCustomizer schedulerFactoryBeanCustomizer(SpringBeanJobFactory springBeanJobFactory) {
        return schedulerFactoryBean -> schedulerFactoryBean.setJobFactory(springBeanJobFactory);
    }

    /**
     * Klasa wewnętrzna realizująca logikę "Wstrzykiwania Zależności" do obiektów spoza Springa.
     * Implementuje ApplicationContextAware, żeby mieć dostęp do fabryki beanów.
     */
    public static class AutoWiringSpringBeanJobFactory extends SpringBeanJobFactory implements ApplicationContextAware {

        private AutowireCapableBeanFactory beanFactory;

        @Override
        public void setApplicationContext(ApplicationContext applicationContext) {
            // Pobieramy fabrykę, która potrafi robić @Autowired na istniejących obiektach
            beanFactory = applicationContext.getAutowireCapableBeanFactory();
        }

        /**
         * To jest najważniejsza metoda. Wywołuje się za każdym razem, gdy Quartz chce uruchomić zadanie.
         */
        @Override
        protected Object createJobInstance(TriggerFiredBundle bundle) throws Exception {
            // 1. Niech Quartz stworzy "czystą" instancję obiektu (np. SendNotificationJob)
            final Object job = super.createJobInstance(bundle);

            // 2. MAGIA: Prosimy Springa, żeby wziął ten obiekt i wstrzyknął w niego zależności.
            // To tutaj pola oznaczone @Autowired przestają być nullem i dostają konkretne serwisy.
            beanFactory.autowireBean(job);

            return job;
        }
    }
}