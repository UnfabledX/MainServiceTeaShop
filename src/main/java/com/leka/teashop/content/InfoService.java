package com.leka.teashop.content;

public interface InfoService {

    PaymentAndDeliveryInfoDto getLastContent();

    PaymentAndDeliveryInfoDto changeAndSavePaymentAndDeliveryContent(PaymentAndDeliveryInfoDto infoDto);
}
