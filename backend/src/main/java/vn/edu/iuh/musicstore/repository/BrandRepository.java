package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.Brand;

public interface BrandRepository extends org.springframework.data.jpa.repository.JpaRepository<Brand, Long>,
    org.springframework.data.jpa.repository.JpaSpecificationExecutor<Brand> {}
