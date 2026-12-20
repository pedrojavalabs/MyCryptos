package com.cryptolabs.feed.portfolio;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface HoldingRepository extends JpaRepository<Holding, Long> {

    List<Holding> findByUserIdOrderByAsset(Long userId);

    Optional<Holding> findByUserIdAndAsset(Long userId, String asset);

    /** Same as {@link #findByUserIdAndAsset} but locks the row (SELECT … FOR UPDATE) until commit. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Holding h where h.userId = :userId and h.asset = :asset")
    Optional<Holding> findForUpdate(Long userId, String asset);
}
