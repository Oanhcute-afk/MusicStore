package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.Shipment;

public interface ShipmentRepository extends org.springframework.data.jpa.repository.JpaRepository<Shipment,
    Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Shipment> {
    @Query("SELECT s.orderId FROM Shipment s WHERE s.id=:id")
    java.util.Optional<Long> orderIdForShipment(@org.springframework.data.repository.query.Param("id") Long id);
    java.util.Optional<Shipment> findByOrderId(Long orderId);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Shipment s WHERE s.orderId=:id")
    java.util.Optional<Shipment> lockByOrderId(@org.springframework.data.repository.query.Param("id") Long id);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Shipment s WHERE s.id=:id")
    java.util.Optional<Shipment> lockShipmentById(@org.springframework.data.repository.query.Param("id") Long id);
}
