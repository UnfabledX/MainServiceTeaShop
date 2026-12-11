package com.leka.teashop.account;

import com.leka.teashop.common.NotFoundException;
import com.leka.teashop.notification.EmailPropertiesConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;

import static com.leka.teashop.account.AccountStatus.ACTIVE;
import static com.leka.teashop.account.AccountStatus.INACTIVE;

@Log4j2
@Service
@Transactional
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    public static final String EMAIL_ALREADY_EXISTS = "The user email already exists";
    public static final String NAME_ALREADY_EXISTS = "The user name already exists";
    private static final Set<String> SORTABLE_FIELDS = Set.of("id", "userName", "email", "firstName", "lastName",
            "phone", "birthday", "role", "accountStatus", "createdAt", "updatedAt");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordEncoder encoder;
    private final UserMapper userMapper;
    private final ApplicationEventPublisher publisher;
    private final EmailPropertiesConfig emailProperties;

    @Override
    public void register(UserDto userDto) {
        if (userRepository.existsByUserName(userDto.getUserName())) {
            throw new UserAlreadyExistsException(NAME_ALREADY_EXISTS, userDto.getUserName());
        }
        if (userRepository.existsByEmail(userDto.getEmail())) {
            throw new UserAlreadyExistsException(EMAIL_ALREADY_EXISTS, userDto.getEmail());
        }
        User user = User.builder()
                .userName(userDto.getUserName())
                .password(encoder.encode(userDto.getPassword()))
                .verificationToken(newToken())
                .verificationTokenTime(LocalDateTime.now())
                .email(userDto.getEmail())
                .role(Role.USER)
                .accountStatus(INACTIVE)
                .build();
        userRepository.save(user);
        publisher.publishEvent(new AccountEmailEvent.VerificationRequested(user.getId(), false));
    }

    @Override
    public String verifyEmailByToken(String verificationToken) {
        Optional<User> userOptional = userRepository.findUserByVerificationToken(verificationToken);
        if (userOptional.isEmpty()) {
            return "redirect:/login?corrupted";
        }
        User user = userOptional.get();
        if (isExpired(user.getVerificationTokenTime(), emailProperties.getTimeToLiveForRegistrationLink())) {
            return "redirect:/login?expired";
        }
        user.setVerificationToken(null);
        user.setVerificationTokenTime(null);
        user.setAccountStatus(ACTIVE);
        return "redirect:/login?verified";
    }

    @Override
    public String renewVerificationLink(String email) {
        Optional<User> userOptional = userRepository.findUserByEmail(email)
                .filter(user -> user.getAccountStatus() == INACTIVE);
        if (userOptional.isEmpty()) {
            return "redirect:/renew?invalid";
        }
        User user = userOptional.get();
        if (!isExpired(user.getVerificationTokenTime(), emailProperties.getTimeToLiveForRegistrationLink())) {
            return "redirect:/login?stillValidLink";
        }
        user.setVerificationToken(newToken());
        user.setVerificationTokenTime(LocalDateTime.now());
        publisher.publishEvent(new AccountEmailEvent.VerificationRequested(user.getId(), true));
        return "redirect:/login?success";
    }

    @Override
    @Transactional(readOnly = true)
    public User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("The user is not found!"));
    }

    @Override
    public void saveUserAndDeliveryDetails(Long userId, UserDetailsDto userDetailsDto,
                                           AddressOfDeliveryDto deliveryDto) {
        userMapper.updateUserDetails(getUser(userId), userDetailsDto, deliveryDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserDetailsDtoForAdmin> getAllUsers(Integer pageNo, Integer pageSize, String sortField,
                                                   String sortDirection) {
        String field = SORTABLE_FIELDS.contains(sortField) ? sortField : "createdAt";
        Sort sort = Sort.Direction.DESC.name().equalsIgnoreCase(sortDirection)
                ? Sort.by(field).descending() : Sort.by(field).ascending();
        return userRepository.findAll(PageRequest.of(Math.max(pageNo - 1, 0), Math.min(pageSize, 100), sort))
                .map(userMapper::toUsersDetailsDtoForAdmin);
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetailsDtoForAdmin findById(Long userId) {
        return userMapper.toUsersDetailsDtoForAdmin(getUser(userId));
    }

    @Override
    public void updateUserDetails(UserDetailsDtoForAdmin userDto) {
        userMapper.updateUserDetails(getUser(userDto.getId()), userDto);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean userNameTakenByAnother(Long userId, String userName) {
        return userName != null && userRepository.findByUserName(userName.strip())
                .filter(other -> !other.getId().equals(userId)).isPresent();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean emailTakenByAnother(Long userId, String email) {
        return email != null && userRepository.findUserByEmail(email.strip())
                .filter(other -> !other.getId().equals(userId)).isPresent();
    }

    @Override
    public void requestPasswordReset(String email) {
        userRepository.findUserByEmail(email)
                .filter(user -> user.getAccountStatus() == ACTIVE)
                .ifPresentOrElse(user -> {
                    user.setPasswordResetToken(newToken());
                    user.setPasswordResetExpires(LocalDateTime.now()
                            .plusMinutes(emailProperties.getTimeToLiveForPasswordResetLink()));
                    publisher.publishEvent(new AccountEmailEvent.PasswordResetRequested(user.getId()));
                }, () -> log.info("Password reset requested for an unknown or inactive e-mail"));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> checkPasswordResetToken(String token) {
        return findValidResetToken(token).map(User::getUsername);
    }

    @Override
    public boolean resetPassword(String token, String newPassword) {
        Optional<User> user = findValidResetToken(token);
        user.ifPresent(u -> {
            u.setPassword(encoder.encode(newPassword));
            u.setPasswordResetToken(null);
            u.setPasswordResetExpires(null);
        });
        return user.isPresent();
    }

    /**
     * Removes expired password reset tokens once an hour.
     */
    @Scheduled(fixedDelayString = "PT1H")
    public void clearExpiredResetTokens() {
        int cleared = userRepository.clearPasswordResetTokensExpiredBefore(LocalDateTime.now());
        if (cleared > 0) {
            log.info("Cleared {} expired password reset tokens", cleared);
        }
    }

    private Optional<User> findValidResetToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return userRepository.findUserByPasswordResetToken(token)
                .filter(user -> user.getAccountStatus() == ACTIVE)
                .filter(user -> user.getPasswordResetExpires() != null
                        && user.getPasswordResetExpires().isAfter(LocalDateTime.now()));
    }

    private static boolean isExpired(LocalDateTime issuedAt, long minutesToLive) {
        return issuedAt == null || issuedAt.plusMinutes(minutesToLive).isBefore(LocalDateTime.now());
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
