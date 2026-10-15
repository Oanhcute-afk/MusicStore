package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.ArticleCategory;

public interface ArticleCategoryRepository extends org.springframework.data.jpa.repository.JpaRepository<ArticleCategory,
    Long> {}
