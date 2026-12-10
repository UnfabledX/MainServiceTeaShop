package com.leka.teashop.catalog;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findByName(String name);

    Page<Product> findByStatusAndTypeIn(ProductStatus status, Collection<ProductType> types, Pageable pageable);

    @Query(value = """
            select * from products
            where status = 'PRESENT'
              and (word_similarity(:search, name) > 0.55 or word_similarity(:search, description) > 0.55)
            order by word_similarity(:search, name) desc
            """,
            countQuery = """
            select count(*) from products
            where status = 'PRESENT'
              and (word_similarity(:search, name) > 0.55 or word_similarity(:search, description) > 0.55)
            """,
            nativeQuery = true)
    Page<Product> searchForSale(String search, Pageable pageable);

    @Query(value = """
            select * from products
            where status = 'PRESENT'
            order by case type
                when 'TEA' then 1 when 'JAMS' then 2 when 'MUSHROOMS' then 3
                when 'HERBS' then 4 when 'OTHERS' then 5 else 6 end, name
            """,
            countQuery = "select count(*) from products where status = 'PRESENT'",
            nativeQuery = true)
    Page<Product> findForSaleOrderedByType(Pageable pageable);
}
