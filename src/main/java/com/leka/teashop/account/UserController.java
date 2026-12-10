package com.leka.teashop.account;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Objects;
import java.util.Optional;

@Controller
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final UserMapper userMapper;
    private final AddressOfDeliveryMapper addressMapper;

    @GetMapping("/register")
    public String getRegistration(Model model) {
        model.addAttribute("user", new UserDto());
        return "registration";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("user") UserDto userDto, BindingResult result,
                           @RequestParam(name = "retypePass", required = false) String passwordConfirm,
                           Model model) {
        if (result.hasErrors() || userDto.getUserName() == null || userDto.getEmail() == null) {
            return "registration";
        }
        if (userDto.getPassword() == null || !userDto.getPassword().equals(passwordConfirm)) {
            model.addAttribute("passwordError", "Passwords don't coincide");
            return "registration";
        }
        userService.register(userDto);
        return "redirect:/register?success";
    }

    @GetMapping("/verifyEmail")
    public String verifyEmail(@RequestParam("token") String verificationToken) {
        return userService.verifyEmailByToken(verificationToken);
    }

    @GetMapping("/renew")
    public String renewFormPage(Model model) {
        model.addAttribute("user", new UserDto());
        return "renew";
    }

    @PostMapping("/renew")
    public String renewVerificationLink(@ModelAttribute("user") UserDto userDto) {
        return userService.renewVerificationLink(userDto.getEmail());
    }

    @GetMapping("/login")
    public String getLogin() {
        return "login";
    }

    @GetMapping("/settings")
    public String getSettings(Model model, @AuthenticationPrincipal User principal) {
        User user = userService.getUser(principal.getId());
        model.addAttribute("user", userMapper.toDto(user));
        model.addAttribute("address", user.getAddressOfDelivery() != null
                ? addressMapper.toDto(user.getAddressOfDelivery()) : new AddressOfDeliveryDto());
        return "user-settings";
    }

    @PostMapping("/settings")
    public String applySettings(@Valid @ModelAttribute("user") UserDetailsDto userDetailsDto, BindingResult resultUser,
                                @Valid @ModelAttribute("address") AddressOfDeliveryDto deliveryDto,
                                BindingResult resultDelivery,
                                @AuthenticationPrincipal User principal) {
        if (resultDelivery.hasErrors() || resultUser.hasErrors()) {
            return "user-settings";
        }
        userService.saveUserAndDeliveryDetails(principal.getId(), userDetailsDto, deliveryDto);
        return "redirect:/settings?success";
    }

    @GetMapping("/resetPassword")
    public String resetPassword() {
        return "reset-password-step-1";
    }

    @PostMapping("/resetPassword")
    public String processResetPassword(@RequestParam("email") String email) {
        userService.requestPasswordReset(email);
        // Same answer whether or not the e-mail is registered.
        return "redirect:/resetPassword?success";
    }

    @GetMapping("/confirmReset")
    public String confirmReset(@RequestParam("token") String token, Model model) {
        Optional<String> userName = userService.checkPasswordResetToken(token);
        if (userName.isEmpty()) {
            return "redirect:/login?tokenInvalid";
        }
        model.addAttribute("user", UserDto.builder().userName(userName.get()).build());
        model.addAttribute("token", token);
        return "reset-password-step-2";
    }

    @PostMapping("/applyNewPassword")
    public String applyNewPassword(@RequestParam("token") String token,
                                   @Valid @ModelAttribute("user") UserDto userDto, BindingResult result,
                                   @RequestParam(name = "retypePass", required = false) String passwordConfirm,
                                   Model model) {
        Optional<String> userName = userService.checkPasswordResetToken(token);
        if (userName.isEmpty()) {
            return "redirect:/login?tokenInvalid";
        }
        userDto.setUserName(userName.get());
        model.addAttribute("token", token);
        if (result.hasFieldErrors("password") || userDto.getPassword() == null) {
            return "reset-password-step-2";
        }
        if (!Objects.equals(userDto.getPassword(), passwordConfirm)) {
            model.addAttribute("passwordError", "Passwords don't coincide");
            return "reset-password-step-2";
        }
        return userService.resetPassword(token, userDto.getPassword())
                ? "redirect:/login?passwordChangedOk"
                : "redirect:/login?tokenInvalid";
    }
}
