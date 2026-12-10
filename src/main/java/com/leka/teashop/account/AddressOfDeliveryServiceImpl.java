package com.leka.teashop.account;

import com.leka.teashop.common.NotFoundException;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class AddressOfDeliveryServiceImpl implements AddressOfDeliveryService {

    private final AddressOfDeliveryRepository addressOfDeliveryRepository;
    private final UserRepository userRepository;
    private final AddressOfDeliveryMapper addressOfDeliveryMapper;

    @Override
    public void updateAddressDelivery(AddressOfDeliveryDto deliveryDto) {
        AddressOfDelivery addressOfDelivery = addressOfDeliveryRepository.findById(deliveryDto.getId())
                .orElseThrow(() -> new NotFoundException("Address of delivery is not found!"));
        addressOfDeliveryMapper.updateEntity(addressOfDelivery, deliveryDto);
        addressOfDeliveryRepository.save(addressOfDelivery);
    }

    @Override
    public AddressOfDeliveryDto findById(Long deliveryId) {
        return addressOfDeliveryRepository.findById(deliveryId)
                .map(addressOfDeliveryMapper::toDto)
                .orElseThrow(() -> new NotFoundException("Address of delivery is not found!"));
    }

    @Override
    public void createAddressDelivery(AddressOfDeliveryDto deliveryDto, Long userId) {
        User currentUser = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("The user is not found!"));
        AddressOfDelivery address = addressOfDeliveryMapper.toEntity(deliveryDto);
        currentUser.setAddressOfDelivery(address);
        userRepository.save(currentUser);
    }
}
