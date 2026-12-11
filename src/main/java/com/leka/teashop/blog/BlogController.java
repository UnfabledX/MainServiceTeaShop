package com.leka.teashop.blog;

import com.leka.teashop.catalog.Product;
import com.leka.teashop.catalog.ProductMapper;
import com.leka.teashop.catalog.ProductService;
import com.leka.teashop.catalog.ProductView;
import com.leka.teashop.catalog.ProductViews;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.leka.teashop.blog.ImageNamingValidator.validateImageNamingInContent;

@Controller
@RequestMapping("/blog")
@RequiredArgsConstructor
public class BlogController {

    public static final String ABOUT_ME_TITLE = "About Me";
    static final int PAGE_SIZE = 6;
    private static final int MENTIONED_PRODUCTS = 4;
    private static final int OTHER_POSTS = 3;
    private static final String IMAGE_NAMING_ERROR =
            "Please, check image names (i.e. \"@{post_image.jpg}\") in the content sections";

    private final PostService postService;
    private final PostViews postViews;
    private final ProductService productService;
    private final ProductMapper productMapper;
    private final ProductViews productViews;

    /**
     * Newest posts first, {@value #PAGE_SIZE} per page. "Show more" asks htmx for the next page with
     * {@code more=true} and gets only the cards and the next button.
     */
    @GetMapping({"", "/", "/main"})
    public String getMainPage(@RequestParam(defaultValue = "1") int page,
                              @RequestParam(required = false) String more,
                              @RequestHeader(value = "HX-Request", required = false) String htmx,
                              Model model) {
        int pageNo = Math.max(page, 1);
        Page<PostResponse> posts = postService.getPosts(
                PageRequest.of(pageNo - 1, PAGE_SIZE, Sort.by("createdAt").descending()));
        model.addAttribute("posts", posts.map(postViews::of).getContent());
        model.addAttribute("nextPageUrl", posts.hasNext() ? "/blog?page=" + (pageNo + 1) : null);
        return more != null && htmx != null ? "blog/index :: more" : "blog/index";
    }

    @GetMapping("/about")
    public String getAbout(Model model) {
        model.addAttribute("post", postViews.of(postService.getPostByTitle(ABOUT_ME_TITLE)));
        return "blog/about";
    }

    @GetMapping("/post/{postId}")
    public String getPost(@PathVariable Long postId, Model model) {
        PostView post = postViews.of(postService.getPostById(postId));
        model.addAttribute("post", post);
        model.addAttribute("mentioned", linkedProducts(post.content()));
        model.addAttribute("otherPosts", postService.getPosts(
                        PageRequest.of(0, OTHER_POSTS + 1, Sort.by("createdAt").descending()))
                .map(postViews::of).stream()
                .filter(other -> !other.id().equals(postId))
                .limit(OTHER_POSTS)
                .toList());
        return "blog/post";
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/edit-about")
    public String getEditAbout(Model model) {
        model.addAttribute("post", postService.getEditPostByTitle(ABOUT_ME_TITLE));
        return aboutEditor(model);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/editAbout")
    public String postEditAbout(@RequestParam(value = "backgroundImage", required = false) MultipartFile bgImage,
                                @Valid @ModelAttribute("post") EditPostDto postDto,
                                BindingResult bindingResult, Model model) {
        if (bindingResult.hasErrors()) {
            return aboutEditor(model);
        }
        postService.editAbout(postDto, bgImage);
        return "redirect:/blog/about";
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/create-post")
    public String getCreatePost(@ModelAttribute("post") PostDto postDto, Model model) {
        return newPostEditor(model);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/addPost")
    public String addPost(@RequestParam(value = "backgroundImage", required = false) MultipartFile bgImage,
                          @RequestParam(value = "postImages", required = false) List<MultipartFile> postImages,
                          @Valid @ModelAttribute("post") PostDto postDto,
                          BindingResult result, Model model) {
        if (!validateImageNamingInContent(postImages, postDto.getContentUA(), postDto.getContentEN())) {
            result.addError(new ObjectError("post", IMAGE_NAMING_ERROR));
        }
        if (result.hasErrors()) {
            return newPostEditor(model);
        }
        PostResponseOnlyId response = postService.addPost(postDto, bgImage, postImages);
        return "redirect:/blog/post/" + response.getId();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/edit-post/{postId}")
    public String getEditPost(@PathVariable Long postId, Model model) {
        model.addAttribute("post", postService.getEditPostDtoById(postId));
        return postEditor(model, postId);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/editPost/{postId}")
    public String editPost(@PathVariable Long postId,
                           @RequestParam(value = "backgroundImage", required = false) MultipartFile bgImage,
                           @RequestParam(value = "postImages", required = false) List<MultipartFile> postImages,
                           @Valid @ModelAttribute("post") EditPostDto postDto,
                           BindingResult result, Model model) {
        if (!validateImageNamingInContent(postImages, postDto.getContentUA(), postDto.getContentEN())) {
            result.addError(new ObjectError("post", IMAGE_NAMING_ERROR));
        }
        if (result.hasErrors()) {
            return postEditor(model, postId);
        }
        postService.editPost(postId, postDto, bgImage, postImages);
        return "redirect:/blog/post/" + postId;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/deletePost/{postId}")
    public String deletePost(@PathVariable Long postId) {
        postService.deleteById(postId);
        return "redirect:/blog";
    }

    // One editor page for a new post, an existing post and "About me".
    private static String newPostEditor(Model model) {
        return editor(model, "new", "/blog/addPost", "/blog");
    }

    private static String postEditor(Model model, Long postId) {
        return editor(model, "edit", "/blog/editPost/" + postId, "/blog/post/" + postId);
    }

    private static String aboutEditor(Model model) {
        return editor(model, "about", "/blog/editAbout", "/blog/about");
    }

    private static String editor(Model model, String mode, String formAction, String cancelUrl) {
        model.addAttribute("mode", mode);
        model.addAttribute("formAction", formAction);
        model.addAttribute("cancelUrl", cancelUrl);
        return "blog/editor";
    }

    /** Shop products the post links to, for the "Mentioned in this post" column; deleted ones are skipped. */
    private List<ProductView> linkedProducts(String content) {
        Set<Long> ids = PostViews.linkedProductIds(content, MENTIONED_PRODUCTS);
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Product> found = productService.findAllById(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        return ids.stream()
                .map(found::get)
                .filter(Objects::nonNull)
                .map(product -> productViews.of(productMapper.toDto(product)))
                .toList();
    }
}
