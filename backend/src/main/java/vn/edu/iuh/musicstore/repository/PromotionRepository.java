package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.Promotion;

public interface PromotionRepository extends org.springframework.data.jpa.repository.JpaRepository<Promotion,
    Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Promotion> {}
