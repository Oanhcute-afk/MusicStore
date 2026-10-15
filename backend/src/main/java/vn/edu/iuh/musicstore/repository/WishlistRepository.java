package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.Wishlist;

public interface WishlistRepository extends org.springframework.data.jpa.repository.JpaRepository<Wishlist,
    Wishlist.WishlistId> {}
