package com.leka.teashop.account;

import org.springframework.data.domain.Page;

import java.util.Optional;

public interface UserService {

    void register(UserDto userDto);

    String verifyEmailByToken(String verificationToken);

    String renewVerificationLink(String email);

    User getUser(Long userId);

    void saveUserAndDeliveryDetails(Long userId, UserDetailsDto userDetailsDto, AddressOfDeliveryDto deliveryDto);

    Page<UserDetailsDtoForAdmin> getAllUsers(Integer pageNo, Integer pageSize, String sortField, String sortDirection);

    UserDetailsDtoForAdmin findById(Long userId);

    void updateUserDetails(UserDetailsDtoForAdmin userDto);

    /** Whether another account than {@code userId} already uses this login. */
    boolean userNameTakenByAnother(Long userId, String userName);

    /** Whether another account than {@code userId} already uses this e-mail. */
    boolean emailTakenByAnother(Long userId, String email);

    /**
     * Sends a reset link if an active account has this e-mail. Says nothing about whether it exists.
     */
    void requestPasswordReset(String email);

    /**
     * @return the user name the token belongs to, if the token is valid and not expired
     */
    Optional<String> checkPasswordResetToken(String token);

    /**
     * @return true if the password was changed; the token can be used only once
     */
    boolean resetPassword(String token, String newPassword);
}
