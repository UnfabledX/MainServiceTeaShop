package com.leka.teashop.blog;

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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static com.leka.teashop.blog.ImageNamingValidator.validateImageNamingInContent;

@Controller
@RequestMapping("/blog")
@RequiredArgsConstructor
public class BlogController {

    public static final int DEFAULT_SIZE = 5;
    public static final String ABOUT_ME_TITLE = "About Me";
    private static final String IMAGE_NAMING_ERROR =
            "Please, check image names (i.e. \"@{post_image.jpg}\") in the content sections";

    private final PostService postService;
    private final PostPageCounter counter;
    private final PostLanguageSwitcher languageSwitcher;

    @GetMapping({"", "/", "/main"})
    public String getMainPage(Model model) {
        counter.setCount(0);
        model.addAttribute("postList", postService.getPosts(getPageRequest()));
        return "blog/index";
    }

    @GetMapping("/loadMorePosts")
    public String loadMorePosts(Model model) {
        counter.increment();
        Page<PostResponse> postResponses = postService.getPosts(getPageRequest());
        model.addAttribute("postList", postResponses);
        return "blog/fragments :: updated-list";
    }

    @GetMapping("/about")
    public String getAbout(Model model) {
        PostResponse post = postService.getPostByTitle(ABOUT_ME_TITLE);
        model.addAttribute("post", post);
        model.addAttribute("content", languageSwitcher.defineLanguageOf(post.getContent()));
        return "blog/about";
    }

    @GetMapping("/post/{postId}")
    public String getPost(@PathVariable Long postId, Model model) {
        PostResponse post = postService.getPostById(postId);
        model.addAttribute("post", post);
        // HTML for the visitor's language; th:utext may not call beans (Thymeleaf restricted mode)
        model.addAttribute("content", languageSwitcher.defineLanguageOf(post.getContent()));
        return "blog/post";
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/edit-about")
    public String getEditAbout(Model model) {
        model.addAttribute("post", postService.getEditPostByTitle(ABOUT_ME_TITLE));
        return "blog/edit-about";
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/editAbout")
    public String postEditAbout(@RequestParam(value = "backgroundImage", required = false) MultipartFile bgImage,
                                @Valid @ModelAttribute("post") EditPostDto postDto,
                                BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return "blog/edit-about";
        }
        postService.editAbout(postDto, bgImage);
        return "redirect:/blog/about";
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/create-post")
    public String getCreatePost(@ModelAttribute("post") PostDto postDto) {
        return "blog/create-post";
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/addPost")
    public String addPost(@RequestParam(value = "backgroundImage", required = false) MultipartFile bgImage,
                          @RequestParam(value = "postImages", required = false) List<MultipartFile> postImages,
                          @Valid @ModelAttribute("post") PostDto postDto,
                          BindingResult result) {
        if (!validateImageNamingInContent(postImages, postDto.getContentUA(), postDto.getContentEN())) {
            result.addError(new ObjectError("post", IMAGE_NAMING_ERROR));
        }
        if (result.hasErrors()) {
            return "blog/create-post";
        }
        PostResponseOnlyId response = postService.addPost(postDto, bgImage, postImages);
        return "redirect:/blog/post/" + response.getId();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/edit-post/{postId}")
    public String getEditPost(@PathVariable Long postId, Model model) {
        model.addAttribute("post", postService.getEditPostDtoById(postId));
        return "blog/edit-post";
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/editPost/{postId}")
    public String editPost(@PathVariable Long postId,
                           @RequestParam(value = "backgroundImage", required = false) MultipartFile bgImage,
                           @RequestParam(value = "postImages", required = false) List<MultipartFile> postImages,
                           @Valid @ModelAttribute("post") EditPostDto postDto,
                           BindingResult result) {
        if (!validateImageNamingInContent(postImages, postDto.getContentUA(), postDto.getContentEN())) {
            result.addError(new ObjectError("post", IMAGE_NAMING_ERROR));
        }
        if (result.hasErrors()) {
            return "blog/edit-post";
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

    private PageRequest getPageRequest() {
        int size = DEFAULT_SIZE * (counter.getCount() + 1);
        return PageRequest.of(0, size, Sort.by("createdAt").descending());
    }
}
