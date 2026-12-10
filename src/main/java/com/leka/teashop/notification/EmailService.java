package com.leka.teashop.notification;

import jakarta.mail.MessagingException;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.ApplicationContext;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.expression.ThymeleafEvaluationContext;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

/**
 * Renders the HTML e-mail templates in {@code resources/emails} and sends them.
 */
@Log4j2
@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final EmailPropertiesConfig properties;
    private final ApplicationContext applicationContext;
    private final SpringTemplateEngine templateEngine;

    public EmailService(JavaMailSender mailSender, EmailPropertiesConfig properties,
                        ApplicationContext applicationContext, MessageSource messageSource) {
        this.mailSender = mailSender;
        this.properties = properties;
        this.applicationContext = applicationContext;
        this.templateEngine = emailTemplateEngine(messageSource);
    }

    public void sendHtml(String to, String subject, String template, Map<String, Object> variables) {
        Locale locale = LocaleContextHolder.getLocale();
        Context context = new Context(locale);
        context.setVariables(variables);
        // lets templates call Spring beans such as @priceCalculator
        context.setVariable(ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME,
                new ThymeleafEvaluationContext(applicationContext, null));
        String body = templateEngine.process(template, context);
        try {
            var message = mailSender.createMimeMessage();
            var helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
            helper.setTo(to);
            helper.setFrom(properties.getSourceAddress());
            helper.setSubject(subject);
            helper.setText(body, true);
            mailSender.send(message);
            log.info("E-mail '{}' sent", template);
        } catch (MessagingException e) {
            throw new IllegalStateException("Cannot build e-mail " + template, e);
        }
    }

    public void sendPlainToAdmin(String from, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(properties.getAdminEmail());
        message.setSubject(subject);
        message.setText(text);
        mailSender.send(message);
    }

    public String adminEmail() {
        return properties.getAdminEmail();
    }

    /**
     * Picks the English subject for English pages and the Ukrainian one otherwise.
     */
    public static String subject(String english, String ukrainian) {
        return "en".equals(LocaleContextHolder.getLocale().getLanguage()) ? english : ukrainian;
    }

    private static SpringTemplateEngine emailTemplateEngine(MessageSource messageSource) {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("emails/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resolver.setCheckExistence(true);
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        engine.setTemplateEngineMessageSource(messageSource);
        return engine;
    }
}
