package com.leka.teashop;

import com.leka.teashop.account.AccountStatus;
import com.leka.teashop.account.Role;
import com.leka.teashop.account.User;
import com.leka.teashop.account.UserRepository;
import com.leka.teashop.catalog.Product;
import com.leka.teashop.catalog.ProductRepository;
import com.leka.teashop.catalog.ProductType;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.Mockito.when;

/**
 * Starts the whole application against a real PostgreSQL (Testcontainers) with the
 * Flyway schema. E-mail sending is mocked.
 */
@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "app.base-url=https://shop.example",
        "email.adminEmail=admin@shop.example",
        "email.sourceAddress=no-reply@shop.example"
})
public abstract class IntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected ProductRepository productRepository;
    @Autowired
    protected PasswordEncoder passwordEncoder;
    @Autowired
    protected JdbcTemplate jdbc;
    @MockitoBean
    protected JavaMailSender mailSender;

    @BeforeEach
    void prepareMailMock() {
        when(mailSender.createMimeMessage()).thenAnswer(invocation -> new MimeMessage((Session) null));
    }

    protected User createUser(Role role, AccountStatus status) {
        String name = "u" + UUID.randomUUID().toString().substring(0, 8);
        return userRepository.save(User.builder()
                .userName(name)
                .email(name + "@example.com")
                .password(passwordEncoder.encode("secret-password"))
                .role(role)
                .accountStatus(status)
                .build());
    }

    protected User createUser(Role role) {
        return createUser(role, AccountStatus.ACTIVE);
    }

    protected Product createProduct(String price) {
        return productRepository.save(Product.builder()
                .name("Tea " + UUID.randomUUID())
                .description("Green tea#&#Green tea")
                .priceUA(new BigDecimal(price))
                .priceEU(new BigDecimal(price).divide(BigDecimal.TEN))
                .type(ProductType.TEA)
                .build());
    }
}
