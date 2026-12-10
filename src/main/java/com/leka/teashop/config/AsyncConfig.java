package com.leka.teashop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.i18n.LocaleContext;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.i18n.SimpleLocaleContext;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Async execution is used for sending emails and for the Google import.
 * The task decorator carries the request locale over to the worker thread,
 * so emails are written in the language the user was browsing in.
 */
@EnableAsync
@EnableScheduling
@Configuration
public class AsyncConfig {

    @Bean
    public TaskDecorator localeTaskDecorator() {
        return runnable -> {
            // Resolve the locale now, on the request thread. The holder's context may be lazy
            // (SessionLocaleResolver reads the session on demand), and by the time the task runs
            // the request has been recycled by Tomcat.
            LocaleContext localeContext = new SimpleLocaleContext(LocaleContextHolder.getLocale());
            return () -> {
                LocaleContext previous = LocaleContextHolder.getLocaleContext();
                try {
                    LocaleContextHolder.setLocaleContext(localeContext);
                    runnable.run();
                } finally {
                    LocaleContextHolder.setLocaleContext(previous);
                }
            };
        };
    }
}
