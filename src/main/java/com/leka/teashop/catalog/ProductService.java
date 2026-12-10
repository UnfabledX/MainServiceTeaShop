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

    Page<ProductDto> getAllProductsForAdmin(PageContext pageContext);

    Page<ProductDto> getAllProductsBySearch(String search, PageContext pageContext);

    Page<ProductDto> getAllProductsForSale(PageContext pageContext, Map<String, Boolean> filters);

    Page<ProductDto> getAllProductsForSale(PageContext pageContext);
}
