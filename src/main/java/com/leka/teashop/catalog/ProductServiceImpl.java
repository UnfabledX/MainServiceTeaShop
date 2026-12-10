package com.leka.teashop.catalog;

import com.leka.teashop.common.NotFoundException;
import com.leka.teashop.common.PageContext;
import com.leka.teashop.integration.google.GoogleService;
import com.leka.teashop.media.MediaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.leka.teashop.catalog.ProductStatus.DELETED;
import static com.leka.teashop.catalog.ProductStatus.PRESENT;

@Log4j2
@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("name", "priceUA", "priceEU", "type", "status", "id");

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final MediaService mediaService;
    private final GoogleService googleService;

    @Override
    @Transactional
    public void addProduct(ProductDto dto, List<MultipartFile> files) {
        log.info("Add product [{}]", dto.getName());
        Product product = productMapper.toEntity(dto);
        uploadedFiles(files).forEach(file -> product.addImage(mediaService.store(file).getId()));
        productRepository.save(product);
        googleService.insertProductIntoGoogleSheets(product);
        googleService.insertImagesOfProductIntoGoogleDrive(product, uploadedFiles(files));
    }

    @Override
    @Transactional
    public void updateProduct(Long id, ProductDto dto, List<MultipartFile> files, boolean deleteImages) {
        Product product = findById(id);
        productMapper.update(product, dto);
        List<MultipartFile> newFiles = uploadedFiles(files);
        if (deleteImages || !newFiles.isEmpty()) {
            removeAllImages(product);
            googleService.deleteImagesOnDriveOf(product.getId());
        }
        newFiles.forEach(file -> product.addImage(mediaService.store(file).getId()));
        productRepository.save(product);
        googleService.insertImagesOfProductIntoGoogleDrive(product, newFiles);
        log.info("Google Sheets: {}", googleService.updateProductRecordInGoogleSheets(product));
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        findById(id).setStatus(DELETED);
    }

    @Override
    @Transactional
    public void activateById(Long id) {
        findById(id).setStatus(PRESENT);
    }

    @Override
    @Transactional(readOnly = true)
    public Product findById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Product " + id + " is not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Product> findAllById(Iterable<Long> ids) {
        return productRepository.findAllById(ids);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductDto> getAllProductsForAdmin(PageContext context) {
        return productRepository.findAll(sortedPage(context)).map(productMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductDto> getAllProductsForSale(PageContext context, Map<String, Boolean> filters) {
        List<ProductType> types = filters.entrySet().stream()
                .filter(Map.Entry::getValue)
                .map(entry -> ProductType.valueOf(entry.getKey()))
                .toList();
        if (types.isEmpty()) {
            return getAllProductsForSale(context);
        }
        return productRepository.findByStatusAndTypeIn(PRESENT, types, sortedPage(context))
                .map(productMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductDto> getAllProductsForSale(PageContext context) {
        return productRepository.findForSaleOrderedByType(unsortedPage(context)).map(productMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductDto> getAllProductsBySearch(String search, PageContext context) {
        return productRepository.searchForSale(search, unsortedPage(context)).map(productMapper::toDto);
    }

    /**
     * Unlinks all images from the product and removes them from storage.
     * The product is flushed first so that the link rows are gone before the images themselves.
     */
    private void removeAllImages(Product product) {
        List<Long> imageIds = product.getImages().stream().map(ProductImage::getImageId).toList();
        if (imageIds.isEmpty()) {
            return;
        }
        product.getImages().clear();
        productRepository.saveAndFlush(product);
        mediaService.deleteAll(imageIds);
    }

    private static List<MultipartFile> uploadedFiles(List<MultipartFile> files) {
        return files == null ? List.of() : files.stream().filter(file -> !file.isEmpty()).toList();
    }

    private static Pageable sortedPage(PageContext context) {
        String field = SORTABLE_FIELDS.contains(context.getSortField()) ? context.getSortField() : "name";
        Sort sort = Sort.Direction.DESC.name().equalsIgnoreCase(context.getSortDirection())
                ? Sort.by(field).descending() : Sort.by(field).ascending();
        return PageRequest.of(Math.max(context.getPageNo() - 1, 0), context.getPageSize(), sort);
    }

    private static Pageable unsortedPage(PageContext context) {
        return PageRequest.of(Math.max(context.getPageNo() - 1, 0), context.getPageSize());
    }
}
