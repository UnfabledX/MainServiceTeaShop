package com.leka.teashop.catalog;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The public shop pages: home, catalog and product page.
 */
@Controller
@RequiredArgsConstructor
public class CatalogController {

    static final int FEATURED_COUNT = 4;
    static final int RELATED_COUNT = 4;
    static final int CATEGORY_PHOTO_CANDIDATES = 5;

    @Value("${web.pageable.default-page-size}")
    private int pageSize;
    private final ProductService productService;
    private final ProductViews productViews;
    private final ProductMapper productMapper;

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("featured", productViews.of(productService
                .findForSale(ProductType.TEA, null, CatalogSort.DEFAULT, 1, FEATURED_COUNT).getContent()));
        model.addAttribute("counts", productService.countForSaleByType());
        model.addAttribute("categoryImages", categoryImages());
        model.addAttribute("categories", ProductType.values());
        return "home";
    }

    /**
     * The catalog. With {@code more} and an htmx request it answers with the next cards only,
     * for the "Show more" button.
     */
    @GetMapping("/catalog")
    public String catalog(@RequestParam(name = "type", required = false) String typeParam,
                          @RequestParam(name = "q", required = false) String search,
                          @RequestParam(name = "sort", defaultValue = "default") String sortParam,
                          @RequestParam(name = "page", defaultValue = "1") int page,
                          @RequestParam(name = "more", defaultValue = "false") boolean more,
                          @RequestHeader(name = "HX-Request", required = false) String htmx,
                          Model model) {
        ProductType type = parseType(typeParam);
        CatalogSort sort = CatalogSort.fromParam(sortParam);
        String query = search == null || search.isBlank() ? null : search.strip();
        int pageNo = Math.max(page, 1);
        Page<ProductDto> products = productService.findForSale(type, query, sort, pageNo, pageSize);
        Map<ProductType, Long> counts = productService.countForSaleByType();

        model.addAttribute("products", productViews.of(products.getContent()));
        model.addAttribute("type", type);
        model.addAttribute("q", query);
        model.addAttribute("sort", sort.getParam());
        model.addAttribute("counts", counts);
        model.addAttribute("totalForSale", counts.values().stream().mapToLong(Long::longValue).sum());
        model.addAttribute("total", products.getTotalElements());
        model.addAttribute("shown", Math.min((long) pageNo * pageSize, products.getTotalElements()));
        model.addAttribute("nextPageUrl", products.hasNext() ? catalogUrl(type, query, sort, pageNo + 1) : null);
        model.addAttribute("categories", ProductType.values());
        model.addAttribute("chipUrls", chipUrls(query, sort));
        if (more && htmx != null) {
            return "catalog :: more";
        }
        return "catalog";
    }

    @GetMapping("/products/{id}")
    public String product(@PathVariable("id") Long id, Model model) {
        ProductView product = productViews.of(productMapper.toDto(productService.findById(id)));
        model.addAttribute("product", product);
        model.addAttribute("related", productViews.of(
                productService.findSimilarForSale(product.type(), product.id(), RELATED_COUNT)));
        return "product";
    }

    /**
     * For each category, a photo of one of its products (the first one that has a photo).
     */
    private Map<ProductType, Long> categoryImages() {
        Map<ProductType, Long> images = new EnumMap<>(ProductType.class);
        for (ProductType type : ProductType.values()) {
            productService.findForSale(type, null, CatalogSort.DEFAULT, 1, CATEGORY_PHOTO_CANDIDATES).stream()
                    .flatMap(product -> product.getImages().stream())
                    .findFirst()
                    .ifPresent(image -> images.put(type, image.getImageId()));
        }
        return images;
    }

    /** Links from the old shop pages. */
    @GetMapping("/showAllProductsForSale")
    public String oldCatalog() {
        return "redirect:/catalog";
    }

    /** Searches from the old header. */
    @RequestMapping("/search")
    public String oldSearch(@RequestParam(name = "search", required = false) String search) {
        return "redirect:" + catalogUrl(null, search, CatalogSort.DEFAULT, 1);
    }

    /**
     * Links of the category chips: the same search and sort, another category. "ALL" is the chip without one.
     */
    static Map<String, String> chipUrls(String query, CatalogSort sort) {
        Map<String, String> urls = new LinkedHashMap<>();
        urls.put("ALL", catalogUrl(null, query, sort, 1));
        for (ProductType type : ProductType.values()) {
            urls.put(type.name(), catalogUrl(type, query, sort, 1));
        }
        return urls;
    }

    static ProductType parseType(String value) {
        return Arrays.stream(ProductType.values())
                .filter(type -> type.name().equalsIgnoreCase(value))
                .findFirst()
                .orElse(null);
    }

    static String catalogUrl(ProductType type, String query, CatalogSort sort, int page) {
        UriComponentsBuilder url = UriComponentsBuilder.fromPath("/catalog");
        if (type != null) {
            url.queryParam("type", type.name());
        }
        if (query != null && !query.isBlank()) {
            url.queryParam("q", query);
        }
        if (sort != CatalogSort.DEFAULT) {
            url.queryParam("sort", sort.getParam());
        }
        if (page > 1) {
            url.queryParam("page", page);
        }
        return url.encode().build().toUriString();
    }
}
