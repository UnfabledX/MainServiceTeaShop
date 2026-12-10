package com.leka.teashop.notification;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "email")
public class EmailPropertiesConfig {

    /** Minutes the e-mail verification link stays valid. */
    private long timeToLiveForRegistrationLink = 15;
    /** Minutes the password reset link stays valid. */
    private long timeToLiveForPasswordResetLink = 15;
    private String sourceAddress;
    private String blogSourceAddress;
    private String adminEmail;
}
