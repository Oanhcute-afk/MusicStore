package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.Category;

public interface CategoryRepository extends org.springframework.data.jpa.repository.JpaRepository<Category,
    Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Category> {}
