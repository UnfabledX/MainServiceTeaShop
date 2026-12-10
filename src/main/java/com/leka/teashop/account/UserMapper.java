package com.leka.teashop.account;

import org.apache.commons.lang3.StringUtils;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserMapper {

    private final AddressOfDeliveryMapper addressOfDeliveryMapper;

    public void updateUserDetails(User user, UserDetailsDto userDetailsDto, AddressOfDeliveryDto deliveryDto) {
        user.setFirstName(userDetailsDto.getFirstName());
        user.setLastName(userDetailsDto.getLastName());
        user.setPhone(userDetailsDto.getPhone());

        if (userDetailsDto.getBirthday() != null) {
            user.setBirthday(userDetailsDto.getBirthday());
        }
        // Always update the user's own address row; the id sent by the form is ignored,
        // otherwise a user could overwrite somebody else's address by changing the hidden field.
        AddressOfDelivery address = user.getAddressOfDelivery() != null
                ? user.getAddressOfDelivery() : new AddressOfDelivery();
        address.setCountry(deliveryDto.getCountry());
        address.setRegion(deliveryDto.getRegion());
        address.setCity(deliveryDto.getCity());
        address.setOperatorName(deliveryDto.getOperatorName());
        address.setNumberOfDepartment(deliveryDto.getNumberOfDepartment());
        address.setZipCode(deliveryDto.getZipCode());
        address.setDeliveryDetails(deliveryDto.getDeliveryDetails());
        user.setAddressOfDelivery(address);
    }

    public void updateUserDetails(User user, UserDetailsDtoForAdmin userDetailsDto) {
        String dtoUsername = userDetailsDto.getUserName();
        if (StringUtils.isNotBlank(dtoUsername)) {
            user.setUserName(dtoUsername);
        }

        String dtoEmail = userDetailsDto.getEmail();
        if (StringUtils.isNotBlank(dtoEmail)) {
            user.setEmail(dtoEmail);
        }

        String dtoFirstName = userDetailsDto.getFirstName();
        if (StringUtils.isNotBlank(dtoFirstName)) {
            user.setFirstName(dtoFirstName);
        }

        String dtoLastName = userDetailsDto.getLastName();
        if (StringUtils.isNotBlank(dtoLastName)) {
            user.setLastName(dtoLastName);
        }

        user.setPhone(userDetailsDto.getPhone());

        if (userDetailsDto.getBirthday() != null) {
            user.setBirthday(userDetailsDto.getBirthday());
        }

        if (userDetailsDto.getRole() != null) {
            user.setRole(userDetailsDto.getRole());
        }
        if (userDetailsDto.getAccountStatus() != null) {
            user.setAccountStatus(userDetailsDto.getAccountStatus());
        }
    }

    public UserDetailsDto toDto(User user) {
        UserDetailsDto userDetailsDto = UserDetailsDto.builder()
                .userName(user.getUsername())
                .email(user.getEmail()).build();
        if (user.getFirstName() != null) {
            userDetailsDto.setFirstName(user.getFirstName());
        }
        if (user.getLastName() != null) {
            userDetailsDto.setLastName(user.getLastName());
        }
        if (user.getPhone() != null) {
            userDetailsDto.setPhone(user.getPhone());
        }
        if (user.getBirthday() != null) {
            userDetailsDto.setBirthday(user.getBirthday());
        }
        return userDetailsDto;
    }

    public UserDetailsDtoForAdmin toUsersDetailsDtoForAdmin(User user) {
        AddressOfDeliveryDto addressDto = addressOfDeliveryMapper.toDto(user.getAddressOfDelivery());
        UserDetailsDtoForAdmin userDetailsDto = UserDetailsDtoForAdmin.builder()
                .id(user.getId())
                .userName(user.getUsername())
                .email(user.getEmail())
                .addressOfDelivery(addressDto)
                .role(user.getRole())
                .accountStatus(user.getAccountStatus())
                .createdAt(user.getCreatedAt()).build();
        if (user.getFirstName() != null) {
            userDetailsDto.setFirstName(user.getFirstName());
        }
        if (user.getLastName() != null) {
            userDetailsDto.setLastName(user.getLastName());
        }
        if (user.getPhone() != null) {
            userDetailsDto.setPhone(user.getPhone());
        }
        if (user.getBirthday() != null) {
            userDetailsDto.setBirthday(user.getBirthday());
        }
        if (user.getUpdatedAt() != null) {
            userDetailsDto.setUpdatedAt(user.getUpdatedAt());
        }
        return userDetailsDto;
    }
}
