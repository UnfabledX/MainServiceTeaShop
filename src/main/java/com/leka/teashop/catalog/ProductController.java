package com.leka.teashop.catalog;

import com.leka.teashop.common.PageContext;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Public shop pages: products for sale, filtering and search.
 */
@Controller
@RequiredArgsConstructor
public class ProductController {

    @Value("${web.pageable.default-page-size}")
    private int defaultPageSize;
    private final Map<String, Boolean> filters;
    private final ProductService productService;

    @PostMapping("/applyFilters")
    public String applyFilters(@RequestParam(name = "tea", required = false) String teaFilter,
                               @RequestParam(name = "mushroom", required = false) String mushroomFilter,
                               @RequestParam(name = "jam", required = false) String jamFilter,
                               @RequestParam(name = "herbs", required = false) String herbFilter,
                               @RequestParam(name = "others", required = false) String othersFilter,
                               @RequestParam(name = "showAll", required = false) String showAll) {
        filters.clear();
        if (!"on".equals(showAll)) {
            filters.put(ProductType.TEA.name(), "on".equalsIgnoreCase(teaFilter));
            filters.put(ProductType.MUSHROOMS.name(), "on".equalsIgnoreCase(mushroomFilter));
            filters.put(ProductType.JAMS.name(), "on".equalsIgnoreCase(jamFilter));
            filters.put(ProductType.HERBS.name(), "on".equalsIgnoreCase(herbFilter));
            filters.put(ProductType.OTHERS.name(), "on".equalsIgnoreCase(othersFilter));
        }
        return "redirect:/showAllProductsForSale?page=1&size=" + defaultPageSize;
    }

    @GetMapping("/showAllProductsForSale")
    public String getAllProductsForSale(@RequestParam(name = "page", defaultValue = "1") Integer pageNo,
                                        @RequestParam(name = "size", required = false) Integer pageSize,
                                        @RequestParam(name = "sort", defaultValue = "name") String sortField,
                                        @RequestParam(name = "dir", defaultValue = "asc") String sortDirection,
                                        @RequestParam(value = "search", required = false) String search,
                                        Model model) {
        int size = pageSize == null ? defaultPageSize : Math.min(pageSize, 100);
        Page<ProductDto> dtoList;
        PageContext pageContext;
        if (search == null || search.isBlank() || "null".equals(search)) {
            pageContext = new PageContext(pageNo, size, sortField, sortDirection);
            dtoList = filters.isEmpty()
                    ? productService.getAllProductsForSale(pageContext)
                    : productService.getAllProductsForSale(pageContext, filters);
        } else {
            pageContext = new PageContext(pageNo, size);
            dtoList = productService.getAllProductsBySearch(search, pageContext);
            if (dtoList.isEmpty()) {
                filters.clear();
                return "redirect:/showAllProductsForSale?noSearchResults";
            }
        }
        addPageAttributes(model, dtoList, pageContext);
        model.addAttribute("search", search);
        return "products-for-sale";
    }

    @RequestMapping("/search")
    public String search(@RequestParam(value = "search", required = false) String search) {
        if (search == null || search.isBlank()) {
            return "redirect:/showAllProductsForSale";
        }
        return "redirect:/showAllProductsForSale?search=" + URLEncoder.encode(search, StandardCharsets.UTF_8);
    }

    static void addPageAttributes(Model model, Page<ProductDto> dtoList, PageContext pageContext) {
        String sortField = pageContext.getSortField() == null ? "name" : pageContext.getSortField();
        String sortDir = pageContext.getSortDirection() == null ? "asc" : pageContext.getSortDirection();
        model.addAttribute("products", dtoList.getContent());
        model.addAttribute("currentPage", pageContext.getPageNo());
        model.addAttribute("totalPages", dtoList.getTotalPages());
        model.addAttribute("totalItems", dtoList.getTotalElements());
        model.addAttribute("sortField", sortField);
        model.addAttribute("sortDir", sortDir);
        model.addAttribute("reverseSortDir", Sort.Direction.ASC.name().equalsIgnoreCase(sortDir) ? "desc" : "asc");
    }
}
