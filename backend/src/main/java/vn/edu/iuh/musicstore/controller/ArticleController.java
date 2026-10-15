package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.model.Article;
import vn.edu.iuh.musicstore.repository.*;
import vn.edu.iuh.musicstore.service.ErrorUtil;

@RestController
@RequestMapping("/api/articles")
public class ArticleController {
    private final ArticleRepository articles;
    private final ArticleCategoryRepository categories;
    public ArticleController(ArticleRepository articles, ArticleCategoryRepository categories) {
        this.articles = articles;
        this.categories = categories;
    }

    @GetMapping
    public Object list() {
        return articles.findByStatusOrderByPublishedAtDesc("PUBLISHED");
    }

    @GetMapping("/categories")
    public Object categories() {
        return categories.findAll();
    }

    @GetMapping("/{id}")
    public Article detail(@PathVariable Long id) {
        return articles.findById(id).filter(a -> "PUBLISHED".equals(a.getStatus())).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy bài viết"));
    }
}
