package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.iuh.musicstore.model.ProductView;

public interface ProductViewRepository extends JpaRepository<ProductView, Long> {}
