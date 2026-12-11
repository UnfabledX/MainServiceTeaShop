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
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.leka.teashop.catalog.ProductStatus.DELETED;
import static com.leka.teashop.catalog.ProductStatus.PRESENT;

@Log4j2
@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private static final double SEARCH_SIMILARITY = 0.55;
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
    public Page<ProductDto> getAllProductsForAdmin(PageContext context, String search) {
        if (search == null || search.isBlank()) {
            return productRepository.findAll(sortedPage(context)).map(productMapper::toDto);
        }
        String pattern = "%" + search.strip().toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        Specification<Product> nameContains = (root, query, cb) ->
                cb.like(cb.lower(root.get("name")), pattern, '!');
        return productRepository.findAll(nameContains, sortedPage(context)).map(productMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductDto> findForSale(ProductType type, String search, CatalogSort sort, int pageNo, int pageSize) {
        String term = search == null || search.isBlank() ? null : search.strip();
        Specification<Product> forSale = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(root.get("status"), PRESENT));
            if (type != null) {
                where.add(cb.equal(root.get("type"), type));
            }
            Expression<Double> nameSimilarity = null;
            if (term != null) {
                // word_similarity comes from the pg_trgm extension; it forgives typos and word endings.
                nameSimilarity = cb.function("word_similarity", Double.class, cb.literal(term), root.get("name"));
                Expression<Double> descriptionSimilarity =
                        cb.function("word_similarity", Double.class, cb.literal(term), root.get("description"));
                where.add(cb.or(cb.gt(nameSimilarity, SEARCH_SIMILARITY), cb.gt(descriptionSimilarity, SEARCH_SIMILARITY)));
            }
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                query.orderBy(catalogOrder(sort, root, cb, nameSimilarity));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        return productRepository.findAll(forSale, PageRequest.of(Math.max(pageNo - 1, 0), pageSize))
                .map(productMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<ProductType, Long> countForSaleByType() {
        Map<ProductType, Long> counts = new EnumMap<>(ProductType.class);
        for (Object[] row : productRepository.countForSaleByType()) {
            counts.put((ProductType) row[0], (Long) row[1]);
        }
        return counts;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductDto> findSimilarForSale(ProductType type, Long excludedId, int limit) {
        return productRepository.findTop8ByStatusAndTypeAndIdNotOrderByName(PRESENT, type, excludedId).stream()
                .limit(limit)
                .map(productMapper::toDto)
                .toList();
    }

    private static List<Order> catalogOrder(CatalogSort sort, Root<Product> root, CriteriaBuilder cb,
                                            Expression<Double> nameSimilarity) {
        Order byName = cb.asc(root.get("name"));
        return switch (sort) {
            case NAME -> List.of(byName);
            case PRICE_ASC -> List.of(cb.asc(root.get("priceUA")), byName);
            case PRICE_DESC -> List.of(cb.desc(root.get("priceUA")), byName);
            case DEFAULT -> nameSimilarity != null
                    ? List.of(cb.desc(nameSimilarity), byName)
                    : List.of(cb.asc(cb.<ProductType, Integer>selectCase(root.get("type"))
                            .when(ProductType.TEA, 1)
                            .when(ProductType.JAMS, 2)
                            .when(ProductType.MUSHROOMS, 3)
                            .when(ProductType.HERBS, 4)
                            .otherwise(5)), byName);
        };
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
}
