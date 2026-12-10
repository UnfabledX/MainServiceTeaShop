package com.leka.teashop.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    /**
     * Number of products for sale in each category, as (type, count) pairs.
     */
    @Query("select p.type, count(p) from Product p where p.status = com.leka.teashop.catalog.ProductStatus.PRESENT group by p.type")
    List<Object[]> countForSaleByType();

    List<Product> findTop8ByStatusAndTypeAndIdNotOrderByName(ProductStatus status, ProductType type, Long id);

    Optional<Product> findByName(String name);
}
