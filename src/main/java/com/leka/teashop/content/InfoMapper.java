package com.leka.teashop.content;

import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface InfoMapper {

    PaymentAndDeliveryInfoDto toDto(PaymentAndDeliveryInfo info);

    PaymentAndDeliveryInfo toEntity(PaymentAndDeliveryInfoDto infoDto);
}
