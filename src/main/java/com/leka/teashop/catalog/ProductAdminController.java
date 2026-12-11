package com.leka.teashop.catalog;

import com.leka.teashop.common.PageContext;
import com.leka.teashop.common.Pager;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.Map;

/**
 * Product management for administrators: the list with search, one form for adding and editing,
 * hiding a product from the shop and putting it back on sale.
 */
@Controller
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class ProductAdminController {

    static final int PAGE_SIZE = 20;
    static final String LIST = "/allProducts";
    /** Notices the list shows once; dropped from the address the admin returns to. */
    private static final List<String> NOTICES = List.of("added", "updated", "hidden", "restored", "waiting", "lang");
    /** List orders offered on the page: {sort field, direction}. */
    private static final Map<String, String[]> ORDERS = Map.of(
            "name", new String[]{"name", "asc"},
            "cheap", new String[]{"priceUA", "asc"},
            "expensive", new String[]{"priceUA", "desc"},
            "hidden", new String[]{"status", "asc"},
            "newest", new String[]{"id", "desc"});

    private final ProductService productService;
    private final ProductMapper productMapper;

    @GetMapping(LIST)
    public String getAllProducts(@RequestParam(name = "page", defaultValue = "1") Integer pageNo,
                                 @RequestParam(name = "q", required = false) String search,
                                 @RequestParam(name = "order", defaultValue = "name") String order,
                                 Model model, HttpServletRequest request) {
        String[] sort = ORDERS.getOrDefault(order, ORDERS.get("name"));
        Page<ProductDto> page = productService.getAllProductsForAdmin(
                new PageContext(Math.max(pageNo, 1), PAGE_SIZE, sort[0], sort[1]), search);
        model.addAttribute("products", page.getContent().stream().map(ProductRow::of).toList());
        model.addAttribute("total", page.getTotalElements());
        model.addAttribute("q", search == null ? "" : search.strip());
        model.addAttribute("order", ORDERS.containsKey(order) ? order : "name");
        model.addAttribute("pager", Pager.of(pageNo, page.getTotalPages(), request));
        model.addAttribute("back", here(request));
        return "list-of-products";
    }

    @GetMapping("/product")
    public String addProductForm(@RequestParam(name = "back", required = false) String back, Model model) {
        return showForm(new ProductForm(), List.of(), back, model);
    }

    @PostMapping("/addProduct")
    public String addProduct(@Valid @ModelAttribute("form") ProductForm form, BindingResult result,
                             @RequestParam(name = "files", required = false) List<MultipartFile> files,
                             @RequestParam(name = "back", required = false) String back, Model model) {
        if (result.hasErrors()) {
            return showForm(form, List.of(), back, model);
        }
        form.setId(null);
        productService.addProduct(form.toDto(), files);
        return "redirect:" + withNotice(backToList(back), "added");
    }

    @GetMapping("/editProduct/{id}")
    public String showUpdateForm(@PathVariable("id") Long productId,
                                 @RequestParam(name = "back", required = false) String back, Model model) {
        ProductDto product = productMapper.toDto(productService.findById(productId));
        return showForm(ProductForm.of(product), product.getImages(), back, model);
    }

    @PostMapping("/updateProduct/{id}")
    public String updateProduct(@PathVariable(name = "id") Long id,
                                @Valid @ModelAttribute("form") ProductForm form, BindingResult result,
                                @RequestParam(name = "files", required = false) List<MultipartFile> files,
                                @RequestParam(name = "deleteImage", required = false) String deleteImage,
                                @RequestParam(name = "back", required = false) String back, Model model) {
        if (result.hasErrors()) {
            form.setId(id);
            return showForm(form, productMapper.toDto(productService.findById(id)).getImages(), back, model);
        }
        form.setId(id);
        // new photos replace the current ones; the box removes them without new ones
        productService.updateProduct(id, form.toDto(), files, "on".equals(deleteImage));
        return "redirect:" + withNotice(backToList(back), "updated");
    }

    @PostMapping("/delete/{id}")
    public String deleteProduct(@PathVariable(name = "id") Long id,
                                @RequestParam(name = "back", required = false) String back) {
        productService.deleteById(id);
        return "redirect:" + withNotice(backToList(back), "hidden");
    }

    @PostMapping("/activate/{id}")
    public String activateProduct(@PathVariable(name = "id") Long id,
                                  @RequestParam(name = "back", required = false) String back) {
        productService.activateById(id);
        return "redirect:" + withNotice(backToList(back), "restored");
    }

    private static String showForm(ProductForm form, List<ProductImage> images, String back, Model model) {
        model.addAttribute("form", form);
        model.addAttribute("images", images == null ? List.of() : images);
        model.addAttribute("types", ProductType.values());
        model.addAttribute("back", backToList(back));
        return "product-form";
    }

    /** The list address as the admin sees it now, without one-time notices. */
    private static String here(HttpServletRequest request) {
        return clean(UriComponentsBuilder.fromPath(request.getRequestURI()).query(request.getQueryString()));
    }

    /**
     * Where to return after a change: the list page the admin came from. Anything that is not the
     * product list on this site gives the first page, so the parameter cannot send anyone elsewhere.
     */
    static String backToList(String back) {
        if (back == null || back.isBlank()) {
            return LIST;
        }
        try {
            UriComponents uri = UriComponentsBuilder.fromUriString(back).build();
            if (uri.getScheme() != null || uri.getHost() != null || !LIST.equals(uri.getPath())) {
                return LIST;
            }
            return clean(UriComponentsBuilder.fromPath(LIST).query(uri.getQuery()));
        } catch (IllegalArgumentException e) {
            return LIST;
        }
    }

    private static String clean(UriComponentsBuilder uri) {
        NOTICES.forEach(uri::replaceQueryParam);
        return uri.build().toUriString();
    }

    private static String withNotice(String url, String notice) {
        return url + (url.contains("?") ? "&" : "?") + notice;
    }
}
