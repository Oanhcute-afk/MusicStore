package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.Article;

public interface ArticleRepository extends org.springframework.data.jpa.repository.JpaRepository<Article, Long>,
    org.springframework.data.jpa.repository.JpaSpecificationExecutor<Article> {
    java.util.List<Article> findByStatusOrderByPublishedAtDesc(String status);
}
