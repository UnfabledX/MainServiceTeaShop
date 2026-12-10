package com.leka.teashop.blog;

import com.leka.teashop.common.NotFoundException;
import com.leka.teashop.media.MediaService;
import com.leka.teashop.media.StoredImage;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static com.leka.teashop.blog.BlogController.ABOUT_ME_TITLE;

/**
 * Blog posts. Content refers to its pictures as {@code @{file name}}; the background picture's
 * name starts with {@link #PREFIX_BACKGROUND_IMAGE}.
 */
@Service
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {

    public static final String PREFIX_BACKGROUND_IMAGE = "background";

    private final MediaService mediaService;
    private final PostRepository postRepository;
    private final PostMapper postMapper;

    @Override
    @Transactional
    public PostResponseOnlyId addPost(PostDto postDto, MultipartFile bgFile, List<MultipartFile> postFiles) {
        Post post = postMapper.toEntity(postDto);
        if (isPresent(bgFile)) {
            addImage(post, bgFile, true);
        }
        uploaded(postFiles).forEach(file -> addImage(post, file, false));
        return postMapper.toResponseOnlyId(postRepository.save(post));
    }

    @Override
    @Transactional(readOnly = true)
    public PostResponse getPostById(Long postId) {
        return postMapper.toResponse(getPost(postId));
    }

    @Override
    @Transactional(readOnly = true)
    public EditPostDto getEditPostDtoById(Long postId) {
        return postMapper.toEditPostDto(getPost(postId));
    }

    @Override
    @Transactional
    public void editPost(Long postId, EditPostDto postDto, MultipartFile bgFile, List<MultipartFile> postFiles) {
        Post post = getPost(postId);
        postMapper.updatePost(post, postDto);
        List<Long> imagesToDelete = new ArrayList<>();
        if (isPresent(bgFile)) {
            imagesToDelete.addAll(removeImages(post, true, null));
            addImage(post, bgFile, true);
        }
        // Pictures no longer referenced by any language version of the content are removed.
        imagesToDelete.addAll(removeImages(post, false, postDto));
        uploaded(postFiles).forEach(file -> addImage(post, file, false));
        postRepository.saveAndFlush(post);
        mediaService.deleteAll(imagesToDelete);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PostResponse> getPosts(Pageable pageable) {
        return postRepository.findAllByTitleNotContaining(pageable, ABOUT_ME_TITLE)
                .map(postMapper::toResponse);
    }

    @Override
    @Transactional
    public PostResponse getPostByTitle(String title) {
        Post post = postRepository.existsByTitleContaining(title)
                ? postRepository.findByTitleContaining(title)
                : postRepository.save(getDefaultInfoAboutMe());
        return postMapper.toResponse(post);
    }

    @Override
    @Transactional
    public void editAbout(EditPostDto postDto, MultipartFile bgFile) {
        Post post = getPost(postDto.getId());
        postMapper.updatePost(post, postDto);
        List<Long> imagesToDelete = new ArrayList<>();
        if (isPresent(bgFile)) {
            imagesToDelete.addAll(removeImages(post, true, null));
            addImage(post, bgFile, true);
        }
        postRepository.saveAndFlush(post);
        mediaService.deleteAll(imagesToDelete);
    }

    @Override
    @Transactional(readOnly = true)
    public EditPostDto getEditPostByTitle(String aboutMeTitle) {
        Post post = postRepository.findByTitleContaining(aboutMeTitle);
        if (post == null) {
            post = getDefaultInfoAboutMe();
        }
        return postMapper.toEditPostDto(post);
    }

    @Override
    @Transactional
    public void deleteById(Long postId) {
        postRepository.findById(postId).ifPresent(post -> {
            List<Long> imageIds = post.getPostImages().stream().map(PostImage::getImageId).toList();
            postRepository.delete(post);
            postRepository.flush();
            mediaService.deleteAll(imageIds);
        });
    }

    /**
     * Detaches background images ({@code background = true}) or content pictures that the
     * given content no longer mentions, and returns their media ids for deletion after flush.
     */
    private static List<Long> removeImages(Post post, boolean background, EditPostDto content) {
        List<Long> removed = new ArrayList<>();
        Iterator<PostImage> iterator = post.getPostImages().iterator();
        while (iterator.hasNext()) {
            PostImage image = iterator.next();
            boolean isBackground = image.getImageName().startsWith(PREFIX_BACKGROUND_IMAGE);
            if (background != isBackground) {
                continue;
            }
            if (!background) {
                String target = "@{%s}".formatted(image.getImageName());
                if (StringUtils.contains(content.getContentUA(), target)
                        || StringUtils.contains(content.getContentEN(), target)) {
                    continue;
                }
            }
            removed.add(image.getImageId());
            iterator.remove();
        }
        return removed;
    }

    private void addImage(Post post, MultipartFile file, boolean background) {
        StoredImage stored = mediaService.store(file);
        String name = background
                ? PREFIX_BACKGROUND_IMAGE + file.getOriginalFilename()
                : file.getOriginalFilename();
        post.addImage(new PostImage(stored.getId(), name, post));
    }

    private Post getPost(Long postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new NotFoundException("Post not found"));
    }

    private static boolean isPresent(MultipartFile file) {
        return file != null && !file.isEmpty();
    }

    private static List<MultipartFile> uploaded(List<MultipartFile> files) {
        return files == null ? List.of() : files.stream().filter(PostServiceImpl::isPresent).toList();
    }

    private static Post getDefaultInfoAboutMe() {
        return Post.builder()
                .title("Про мене#&#" + ABOUT_ME_TITLE)
                .subtitle("Чим я займаюсь#&#This is what I do.")
                .content("<p>Необхідно заповнити</p>#&#<p>Need to fill it up</p>")
                .author("admin")
                .postImages(new ArrayList<>())
                .build();
    }
}
