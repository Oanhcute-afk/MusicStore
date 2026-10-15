package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.StockReceipt;

public interface StockReceiptRepository extends org.springframework.data.jpa.repository.JpaRepository<StockReceipt,
    Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<StockReceipt> {
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from StockReceipt r where r.id=:id")
    java.util.Optional<StockReceipt> lockById(@org.springframework.data.repository.query.Param("id") Long id);
}
