package com.leka.teashop.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContext;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.task.TaskDecorator;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class AsyncConfigTest {

    @AfterEach
    void reset() {
        LocaleContextHolder.resetLocaleContext();
    }

    /**
     * SessionLocaleResolver installs a lazy context that reads the HTTP session. Once Tomcat
     * recycles the request, reading it throws, so the task must not keep that context.
     */
    @Test
    void taskGetsTheLocaleResolvedBeforeTheRequestEnded() {
        AtomicBoolean requestRecycled = new AtomicBoolean(false);
        LocaleContext sessionBacked = () -> {
            if (requestRecycled.get()) {
                throw new IllegalStateException("The request object has been recycled");
            }
            return Locale.ENGLISH;
        };
        LocaleContextHolder.setLocaleContext(sessionBacked);
        AtomicReference<Locale> seenByTask = new AtomicReference<>();
        TaskDecorator decorator = new AsyncConfig().localeTaskDecorator();

        Runnable task = decorator.decorate(() -> seenByTask.set(LocaleContextHolder.getLocale()));
        requestRecycled.set(true);
        task.run();

        assertThat(seenByTask.get()).isEqualTo(Locale.ENGLISH);
    }
}
