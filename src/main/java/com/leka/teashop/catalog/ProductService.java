package com.leka.teashop.catalog;

import com.leka.teashop.common.PageContext;
import org.springframework.data.domain.Page;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

public interface ProductService {

    void addProduct(ProductDto product, List<MultipartFile> files);

    void updateProduct(Long id, ProductDto request, List<MultipartFile> files, boolean deleteImages);

    void deleteById(Long id);

    void activateById(Long id);

    Product findById(Long id);

    List<Product> findAllById(Iterable<Long> ids);

    /**
     * All products, hidden ones included; with a search, those whose name contains it (any case).
     */
    Page<ProductDto> getAllProductsForAdmin(PageContext pageContext, String search);

    /**
     * Products for sale, optionally of one category and matching a search phrase
     * (fuzzy, in the name or the description).
     *
     * @param type   the category, or null for all
     * @param search the search phrase, or null or blank for none
     * @param pageNo the page, counted from 1
     */
    Page<ProductDto> findForSale(ProductType type, String search, CatalogSort sort, int pageNo, int pageSize);

    /**
     * Number of products for sale in each category; categories without products are missing.
     */
    Map<ProductType, Long> countForSaleByType();

    /**
     * Other products for sale of the same category, by name.
     */
    List<ProductDto> findSimilarForSale(ProductType type, Long excludedId, int limit);
}
