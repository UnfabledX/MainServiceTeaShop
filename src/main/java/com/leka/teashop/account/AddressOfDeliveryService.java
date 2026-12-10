package com.leka.teashop.account;

public interface AddressOfDeliveryService {
    void updateAddressDelivery(AddressOfDeliveryDto deliveryDto);

    AddressOfDeliveryDto findById(Long deliveryId);

    void createAddressDelivery(AddressOfDeliveryDto deliveryDto, Long userId);
}
