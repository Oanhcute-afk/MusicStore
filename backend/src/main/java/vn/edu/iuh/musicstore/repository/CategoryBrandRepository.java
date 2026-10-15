package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.CategoryBrand;

public interface CategoryBrandRepository extends org.springframework.data.jpa.repository.JpaRepository<CategoryBrand,
    CategoryBrand.CategoryBrandId> {}
