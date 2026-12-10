package com.leka.teashop.account;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AddressOfDeliveryRepository extends JpaRepository<AddressOfDelivery, Long> {

}
