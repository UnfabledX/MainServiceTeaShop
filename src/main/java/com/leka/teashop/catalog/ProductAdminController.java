package com.leka.teashop.catalog;

import com.leka.teashop.common.PageContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Product management for administrators.
 */
@Controller
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class ProductAdminController {

    @Value("${web.pageable.default-page-size}")
    private int defaultPageSize;
    private final ProductService productService;
    private final ProductMapper productMapper;

    @GetMapping("/product")
    public String addProductForm(@ModelAttribute("request") ProductDto dto,
                                 @RequestParam(name = "page", required = false, defaultValue = "1") Integer page,
                                 Model model) {
        model.addAttribute("page", page);
        return "add-product";
    }

    @GetMapping("/allProducts")
    public String getAllProducts(@RequestParam(name = "page", defaultValue = "1") Integer pageNo,
                                 @RequestParam(name = "size", required = false) Integer pageSize,
                                 @RequestParam(name = "sort", defaultValue = "name") String sortField,
                                 @RequestParam(name = "dir", defaultValue = "asc") String sortDirection,
                                 Model model) {
        PageContext pageContext = new PageContext(pageNo, pageSize == null ? defaultPageSize : pageSize,
                sortField, sortDirection);
        Page<ProductDto> dtoList = productService.getAllProductsForAdmin(pageContext);
        addPageAttributes(model, dtoList, pageContext);
        return "list-of-products";
    }

    @GetMapping("/editProduct/{id}")
    public String showUpdateForm(@PathVariable("id") Long productId,
                                 @RequestParam(name = "page", required = false) Integer page,
                                 Model model) {
        model.addAttribute("product", productMapper.toDto(productService.findById(productId)));
        model.addAttribute("page", page);
        return "update-product";
    }

    @PostMapping("/addProduct")
    public String addProduct(@RequestParam(name = "files", required = false) List<MultipartFile> files,
                             @Valid @ModelAttribute("request") ProductDto request, BindingResult result,
                             @RequestParam(name = "page", required = false, defaultValue = "1") Integer page,
                             Model model) {
        if (result.hasErrors()) {
            return addProductForm(request, page, model);
        }
        productService.addProduct(request, files);
        return "redirect:/allProducts?page=" + page + "&addSuccess";
    }

    @PostMapping("/delete/{id}")
    public String deleteProduct(@PathVariable(name = "id") Long id) {
        productService.deleteById(id);
        return "redirect:/allProducts";
    }

    @PostMapping("/activate/{id}")
    public String activateProduct(@PathVariable(name = "id") Long id) {
        productService.activateById(id);
        return "redirect:/allProducts";
    }

    @PostMapping("/updateProduct/{id}")
    public String updateProduct(@Valid @ModelAttribute("request") ProductDto request,
                                BindingResult result, Model model,
                                @PathVariable(name = "id") Long id,
                                @RequestParam(name = "files", required = false) List<MultipartFile> files,
                                @RequestParam(name = "page", required = false, defaultValue = "1") Integer page,
                                @RequestParam(name = "deleteImage", required = false) String deleteImage) {
        if (result.hasErrors()) {
            return showUpdateForm(id, page, model);
        }
        boolean hasNewFiles = files != null && files.stream().anyMatch(file -> !file.isEmpty());
        boolean deleteImages = "on".equals(deleteImage);
        if (hasNewFiles && deleteImages) {
            return "redirect:/editProduct/" + id + "?page=" + page + "&oneOptionMustBeChosen";
        }
        productService.updateProduct(id, request, files, deleteImages);
        return "redirect:/allProducts?page=" + page + "&updateSuccess";
    }

    private static void addPageAttributes(Model model, Page<ProductDto> dtoList, PageContext pageContext) {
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
