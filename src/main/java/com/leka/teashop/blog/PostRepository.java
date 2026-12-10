package com.leka.teashop.blog;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {

    @EntityGraph(type = EntityGraph.EntityGraphType.FETCH, value = "post_entity-graph")
    Page<Post> findAllByTitleNotContaining(Pageable pageable, String titleAboutMe);

    Post findByTitleContaining(String title);

    boolean existsByTitleContaining(String title);
}
